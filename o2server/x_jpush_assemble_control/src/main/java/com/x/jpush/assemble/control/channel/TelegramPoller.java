package com.x.jpush.assemble.control.channel;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.message.MessageConnector;

/**
 * 接收员工发给机器人的消息, 用于绑定和解除绑定.
 * <p>
 * 主动向 Telegram 查询, O2OA 不需要对外网开放. 机器人必须专用, 不能同时被其他程序读取消息.
 */
public class TelegramPoller extends Thread {

	private static final Logger LOGGER = LoggerFactory.getLogger(TelegramPoller.class);

	private static final int LONG_POLL_SECONDS = 25;
	private static final long CODE_EXPIRE = 10 * 60 * 1000L;
	private static final SecureRandom RANDOM = new SecureRandom();

	/** 绑定码, 只能使用一次 */
	private static final Map<String, Code> CODES = new ConcurrentHashMap<>();

	private static volatile TelegramPoller instance;
	private static volatile String botUsername = "";
	private static volatile String lastError = "";

	private volatile boolean running = true;

	private static class Code {

		final String person;
		final long expire;

		Code(String person) {
			this.person = person;
			this.expire = System.currentTimeMillis() + CODE_EXPIRE;
		}
	}

	private TelegramPoller() {
		super("TelegramPoller");
		this.setDaemon(true);
	}

	public static synchronized void startup() {
		if (instance == null) {
			instance = new TelegramPoller();
			instance.start();
		}
	}

	public static synchronized void shutdown() {
		if (instance != null) {
			instance.running = false;
			instance.interrupt();
			instance = null;
		}
	}

	public static String botUsername() {
		return botUsername;
	}

	public static String lastError() {
		return lastError;
	}

	/** 为当前用户生成绑定码, 之前没有用掉的作废. */
	public static String createCode(String person) {
		long now = System.currentTimeMillis();
		CODES.values().removeIf(o -> o.expire < now || o.person.equals(person));
		byte[] bytes = new byte[18];
		RANDOM.nextBytes(bytes);
		String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		CODES.put(code, new Code(person));
		return code;
	}

	@Override
	public void run() {
		String token = "";
		long offset = 0;
		while (running) {
			try {
				PushChannels config = PushChannels.current();
				PushChannels.Telegram telegram = config.getTelegram();
				if (!telegram.isEnable() || StringUtils.isBlank(telegram.getBotToken())) {
					token = "";
					botUsername = "";
					lastError = "";
					sleep(5000);
					continue;
				}
				TelegramClient client = new TelegramClient(config);
				if (!token.equals(telegram.getBotToken())) {
					botUsername = username(client);
					token = telegram.getBotToken();
					offset = 0;
				}
				JsonObject params = new JsonObject();
				params.addProperty("offset", offset);
				params.addProperty("timeout", LONG_POLL_SECONDS);
				JsonArray allowed = new JsonArray();
				allowed.add("message");
				allowed.add("my_chat_member");
				params.add("allowed_updates", allowed);
				TelegramClient.Reply reply = client.call("getUpdates", params, (LONG_POLL_SECONDS + 15) * 1000);
				if (!reply.ok()) {
					throw new IllegalStateException(reply.status == 409 ? "这个机器人正在被其他程序使用, 请换一个专用的机器人" : reply.description());
				}
				lastError = "";
				for (JsonElement element : reply.json.getAsJsonArray("result")) {
					JsonObject update = element.getAsJsonObject();
					offset = update.get("update_id").getAsLong() + 1;
					handle(client, telegram, update);
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			} catch (Exception e) {
				if (!running) {
					return;
				}
				String message = StringUtils.defaultString(e.getMessage(), e.getClass().getSimpleName());
				// 同样的错误只记录一次, 避免刷屏
				if (!message.equals(lastError)) {
					LOGGER.warn("Telegram 机器人连接异常: {}", message);
				}
				lastError = message;
				try {
					sleep(15000);
				} catch (InterruptedException ie) {
					Thread.currentThread().interrupt();
					return;
				}
			}
		}
	}

	static String username(TelegramClient client) throws Exception {
		TelegramClient.Reply reply = client.call("getMe", new JsonObject(), 20000);
		if (!reply.ok()) {
			throw new TemplateException(
					reply.status == 401 || reply.status == 404 ? "机器人 token 不正确" : reply.description());
		}
		return PayloadBuilder.string(reply.json.getAsJsonObject("result"), "username");
	}

	private static void handle(TelegramClient client, PushChannels.Telegram config, JsonObject update) {
		try {
			if (update.has("my_chat_member")) {
				JsonObject member = update.getAsJsonObject("my_chat_member");
				if ("kicked".equals(PayloadBuilder.string(member.getAsJsonObject("new_chat_member"), "status"))) {
					DeviceStore.unbind(MessageConnector.CONSUME_TELEGRAM, null,
							PayloadBuilder.string(member.getAsJsonObject("chat"), "id"));
				}
				return;
			}
			if (!update.has("message")) {
				return;
			}
			JsonObject message = update.getAsJsonObject("message");
			JsonObject chat = message.getAsJsonObject("chat");
			// 只处理私聊, 群里的消息不理会
			if (!"private".equals(PayloadBuilder.string(chat, "type"))) {
				return;
			}
			String chatId = PayloadBuilder.string(chat, "id");
			String text = PayloadBuilder.string(message, "text").trim();
			if (text.startsWith("/start ")) {
				Code code = CODES.remove(text.substring(7).trim());
				if (code != null && code.expire >= System.currentTimeMillis()) {
					DeviceStore.bind(MessageConnector.CONSUME_TELEGRAM, code.person, chatId, "chat", true);
					LOGGER.info("{} 绑定了 Telegram.", code.person);
					reply(client, chatId, config.getBindReply(), code.person);
				} else {
					reply(client, chatId, "绑定链接已失效，请回到 O2OA 重新获取。", "");
				}
			} else if (text.equals("/stop")) {
				DeviceStore.unbind(MessageConnector.CONSUME_TELEGRAM, null, chatId);
				reply(client, chatId, config.getUnbindReply(), "");
			} else {
				reply(client, chatId, config.getHelpReply(), "");
			}
		} catch (Exception e) {
			LOGGER.error(e);
		}
	}

	private static void reply(TelegramClient client, String chatId, String template, String person) throws Exception {
		JsonObject variables = new JsonObject();
		variables.addProperty("person", person);
		JsonObject params = new JsonObject();
		params.addProperty("chat_id", chatId);
		params.addProperty("text", new TemplateEngine(TemplateEngine.Escape.NONE).render(template, variables));
		client.call("sendMessage", params, 20000);
	}

}

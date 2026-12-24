package com.x.jpush.assemble.control.channel;

import java.io.IOException;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonObject;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.gson.XGsonBuilder;

/** Telegram Bot API. */
class TelegramClient {

	private static final int READ_TIMEOUT = 20000;
	private static final int MAX_WAIT = 30;
	private static final int MAX_TEXT = 4096;
	private static final int MAX_CAPTION = 1024;

	private final PushChannels config;

	TelegramClient(PushChannels config) {
		this.config = config;
	}

	static class Reply {

		final int status;
		final JsonObject json;

		Reply(int status, JsonObject json) {
			this.status = status;
			this.json = json;
		}

		boolean ok() {
			return "true".equals(PayloadBuilder.string(json, "ok"));
		}

		String description() {
			return StringUtils.defaultIfBlank(PayloadBuilder.string(json, "description"), "HTTP " + status);
		}

		/** 用户停用了机器人或账号已不存在. */
		boolean gone() {
			return status == 403 || (status == 400 && description().contains("chat not found"));
		}

		int retryAfter() {
			JsonObject parameters = json.has("parameters") && json.get("parameters").isJsonObject()
					? json.getAsJsonObject("parameters")
					: new JsonObject();
			String value = PayloadBuilder.string(parameters, "retry_after");
			return StringUtils.isNumeric(value) ? Integer.parseInt(value) : 1;
		}
	}

	Reply call(String method, JsonObject params, int readTimeout) throws IOException {
		if (StringUtils.isBlank(config.getTelegram().getBotToken())) {
			throw new IOException("没有填写机器人 token");
		}
		HttpSender.Response response = HttpSender.post(config.getProxy(),
				config.getTelegram().getApiUrl() + "/bot" + config.getTelegram().getBotToken() + "/" + method,
				"application/json; charset=utf-8", XGsonBuilder.instance().toJson(params), null, readTimeout);
		return new Reply(response.status, response.json());
	}

	/** 发送消息. 格式或按钮不被接受时, 改为不带格式的文字再发一次, 避免漏掉通知. */
	Reply send(String chatId, JsonObject payload) throws IOException, InterruptedException {
		JsonObject params = payload.deepCopy();
		String method = PayloadBuilder.string(params, "method");
		params.remove("method");
		params.addProperty("chat_id", chatId);
		Reply reply = call(method, params, READ_TIMEOUT);
		if (reply.status == 429 && reply.retryAfter() <= MAX_WAIT) {
			Thread.sleep(reply.retryAfter() * 1000L);
			reply = call(method, params, READ_TIMEOUT);
		}
		if (reply.status == 400 && !reply.gone()) {
			JsonObject plain = plain(params);
			if (plain != null) {
				Reply second = call("sendMessage", plain, READ_TIMEOUT);
				if (second.ok()) {
					second.json.addProperty("description", "已改为纯文字发送, 原因: " + reply.description());
					return second;
				}
			}
		}
		return reply;
	}

	private static JsonObject plain(JsonObject params) {
		String text = StringUtils.defaultIfBlank(PayloadBuilder.string(params, "text"),
				PayloadBuilder.string(params, "caption"));
		if (StringUtils.isBlank(text)) {
			return null;
		}
		String mode = PayloadBuilder.string(params, "parse_mode");
		if ("HTML".equalsIgnoreCase(mode)) {
			text = TemplateEngine.plain(text);
		} else if (StringUtils.isNotBlank(mode)) {
			text = text.replaceAll("\\\\([_*\\[\\]()~`>#+\\-=|{}.!\\\\])", "$1");
		}
		JsonObject o = new JsonObject();
		o.add("chat_id", params.get("chat_id"));
		o.addProperty("text", StringUtils.truncate(text, MAX_TEXT));
		return o;
	}

	/** 发送前检查长度, 用于预览时提示. */
	static String warning(JsonObject payload) {
		String mode = PayloadBuilder.string(payload, "parse_mode");
		String text = PayloadBuilder.string(payload, "text");
		String caption = PayloadBuilder.string(payload, "caption");
		if ("HTML".equalsIgnoreCase(mode)) {
			text = TemplateEngine.plain(text);
			caption = TemplateEngine.plain(caption);
		}
		if (text.length() > MAX_TEXT) {
			return "正文超过 " + MAX_TEXT + " 字, 发送时会改为纯文字并截断";
		}
		return caption.length() > MAX_CAPTION ? "带图片时正文不能超过 " + MAX_CAPTION + " 字, 发送时会改为不带图片" : "";
	}

}

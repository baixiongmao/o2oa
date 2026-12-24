package com.x.base.core.project.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonObject;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.message.MessageConnector;
import com.x.base.core.project.tools.BaseTools;

/**
 * FCM 和 Telegram 推送配置, 保存在 config/pushChannels.json.
 * <p>
 * 文件修改后自动重新读取, 不需要重启.
 */
public class PushChannels extends ConfigObject {

	private static final long serialVersionUID = 4120384425109267417L;

	public static final String PATH_CONFIG = "config/pushChannels.json";

	/** 默认开启推送的消息类型, 都是需要本人处理或知晓的消息 */
	private static final String[] DEFAULT_EVENTS = { MessageConnector.TYPE_TASK_CREATE, MessageConnector.TYPE_TASK_URGE,
			MessageConnector.TYPE_TASK_EXPIRE, MessageConnector.TYPE_TASK_PRESS, MessageConnector.TYPE_READ_CREATE,
			MessageConnector.TYPE_MEETING_INVITE, MessageConnector.TYPE_MEETING_DELETE,
			MessageConnector.TYPE_CALENDAR_ALARM, MessageConnector.TYPE_CMS_PUBLISH,
			MessageConnector.TYPE_ATTENDANCE_CHECK_IN_ALERT, MessageConnector.TYPE_ATTENDANCE_CHECK_IN_EXCEPTION };

	private static PushChannels instance;
	private static long loadedTime = -1L;
	private static long loadedSize = -1L;

	@FieldDescribe("O2OA 访问地址, 用于生成消息中的链接.")
	private String webUrl;
	@FieldDescribe("访问外网使用的代理.")
	private Proxy proxy;
	@FieldDescribe("Telegram 推送.")
	private Telegram telegram;
	@FieldDescribe("FCM 推送.")
	private Fcm fcm;

	public static PushChannels defaultInstance() {
		PushChannels o = new PushChannels();
		o.webUrl = "";
		o.proxy = new Proxy();
		o.telegram = new Telegram();
		o.fcm = new Fcm();
		for (String type : DEFAULT_EVENTS) {
			o.telegram.getEvents().put(type, new Event());
			o.fcm.getEvents().put(type, new Event());
		}
		return o;
	}

	private static Path path() {
		return Paths.get(BaseTools.getBasePath(), PATH_CONFIG);
	}

	public static synchronized PushChannels current() throws IOException {
		Path path = path();
		if (!Files.isRegularFile(path)) {
			if (instance == null || loadedTime != -1L) {
				instance = defaultInstance();
				loadedTime = -1L;
			}
			return instance;
		}
		long time = Files.getLastModifiedTime(path).toMillis();
		long size = Files.size(path);
		if (instance == null || time != loadedTime || size != loadedSize) {
			PushChannels o = XGsonBuilder.instance().fromJson(Files.readString(path, StandardCharsets.UTF_8),
					PushChannels.class);
			instance = o == null ? defaultInstance() : o;
			loadedTime = time;
			loadedSize = size;
		}
		return instance;
	}

	/** 先写临时文件再替换, 避免其他应用读到写了一半的配置. */
	public static synchronized void save(PushChannels config) throws IOException {
		Path path = path();
		Files.createDirectories(path.getParent());
		Path temp = path.resolveSibling(path.getFileName() + ".tmp");
		Files.writeString(temp, XGsonBuilder.toJson(config), StandardCharsets.UTF_8);
		Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		instance = null;
	}

	/** 指定通道是否需要推送这类消息. */
	public static boolean enabled(String channel, String type) throws IOException {
		Channel o = current().channel(channel);
		if (o == null || !o.isEnable()) {
			return false;
		}
		Event event = o.getEvents().get(type);
		return event != null && event.isEnable();
	}

	public Channel channel(String name) {
		if (MessageConnector.CONSUME_TELEGRAM.equals(name)) {
			return getTelegram();
		}
		if (MessageConnector.CONSUME_FCM.equals(name)) {
			return getFcm();
		}
		return null;
	}

	public String getWebUrl() {
		return StringUtils.stripEnd(StringUtils.trimToEmpty(webUrl), "/");
	}

	public void setWebUrl(String webUrl) {
		this.webUrl = webUrl;
	}

	public Proxy getProxy() {
		if (proxy == null) {
			proxy = new Proxy();
		}
		return proxy;
	}

	public void setProxy(Proxy proxy) {
		this.proxy = proxy;
	}

	public Telegram getTelegram() {
		if (telegram == null) {
			telegram = new Telegram();
		}
		return telegram;
	}

	public void setTelegram(Telegram telegram) {
		this.telegram = telegram;
	}

	public Fcm getFcm() {
		if (fcm == null) {
			fcm = new Fcm();
		}
		return fcm;
	}

	public void setFcm(Fcm fcm) {
		this.fcm = fcm;
	}

	public static class Proxy extends ConfigObject {

		private static final long serialVersionUID = -5310983402114263912L;

		public static final String TYPE_NONE = "none";
		public static final String TYPE_HTTP = "http";
		public static final String TYPE_SOCKS = "socks";

		@FieldDescribe("代理类型: none, http, socks.")
		private String type;
		@FieldDescribe("主机.")
		private String host;
		@FieldDescribe("端口.")
		private Integer port;
		@FieldDescribe("用户名, 仅 http 代理支持.")
		private String username;
		@FieldDescribe("密码, 仅 http 代理支持.")
		private String password;

		public String getType() {
			return StringUtils.defaultIfBlank(type, TYPE_NONE);
		}

		public void setType(String type) {
			this.type = type;
		}

		public String getHost() {
			return StringUtils.trimToEmpty(host);
		}

		public void setHost(String host) {
			this.host = host;
		}

		public Integer getPort() {
			return port == null ? 0 : port;
		}

		public void setPort(Integer port) {
			this.port = port;
		}

		public String getUsername() {
			return StringUtils.trimToEmpty(username);
		}

		public void setUsername(String username) {
			this.username = username;
		}

		public String getPassword() {
			return StringUtils.defaultString(password);
		}

		public void setPassword(String password) {
			this.password = password;
		}
	}

	public abstract static class Channel extends ConfigObject {

		private static final long serialVersionUID = 1880473341285514376L;

		@FieldDescribe("是否启用.")
		private Boolean enable;
		@FieldDescribe("默认模板, 消息类型没有单独设置模板时使用.")
		private JsonObject defaultTemplate;
		@FieldDescribe("各消息类型的设置.")
		private Map<String, Event> events;

		public boolean isEnable() {
			return BooleanUtils.isTrue(enable);
		}

		public void setEnable(Boolean enable) {
			this.enable = enable;
		}

		public JsonObject getDefaultTemplate() {
			return defaultTemplate;
		}

		public void setDefaultTemplate(JsonObject defaultTemplate) {
			this.defaultTemplate = defaultTemplate;
		}

		public Map<String, Event> getEvents() {
			if (events == null) {
				events = new LinkedHashMap<>();
			}
			return events;
		}

		public void setEvents(Map<String, Event> events) {
			this.events = events;
		}
	}

	public static class Telegram extends Channel {

		private static final long serialVersionUID = 6032297415580316021L;

		private static final String DEFAULT_APIURL = "https://api.telegram.org";

		@FieldDescribe("机器人 token.")
		private String botToken;
		@FieldDescribe("Telegram 接口地址.")
		private String apiUrl;
		@FieldDescribe("绑定成功后机器人的回复.")
		private String bindReply;
		@FieldDescribe("解除绑定后机器人的回复.")
		private String unbindReply;
		@FieldDescribe("收到其他内容时机器人的回复.")
		private String helpReply;

		public String getBotToken() {
			return StringUtils.trimToEmpty(botToken);
		}

		public void setBotToken(String botToken) {
			this.botToken = botToken;
		}

		public String getApiUrl() {
			return StringUtils.stripEnd(StringUtils.defaultIfBlank(StringUtils.trim(apiUrl), DEFAULT_APIURL), "/");
		}

		public void setApiUrl(String apiUrl) {
			this.apiUrl = apiUrl;
		}

		public String getBindReply() {
			return StringUtils.defaultIfBlank(bindReply,
					"绑定成功，{{person | name}}。以后会在这里收到 O2OA 的消息，发送 /stop 可以解除绑定。");
		}

		public void setBindReply(String bindReply) {
			this.bindReply = bindReply;
		}

		public String getUnbindReply() {
			return StringUtils.defaultIfBlank(unbindReply, "已解除绑定，不会再收到 O2OA 的消息。");
		}

		public void setUnbindReply(String unbindReply) {
			this.unbindReply = unbindReply;
		}

		public String getHelpReply() {
			return StringUtils.defaultIfBlank(helpReply, "请在 O2OA 的“个人设置 - 消息推送”中绑定 Telegram。");
		}

		public void setHelpReply(String helpReply) {
			this.helpReply = helpReply;
		}
	}

	public static class Fcm extends Channel {

		private static final long serialVersionUID = -2205419632180937345L;

		@FieldDescribe("Firebase 服务账号 json 文件的内容.")
		private String serviceAccount;

		public String getServiceAccount() {
			return StringUtils.trimToEmpty(serviceAccount);
		}

		public void setServiceAccount(String serviceAccount) {
			this.serviceAccount = serviceAccount;
		}
	}

	public static class Event extends ConfigObject {

		private static final long serialVersionUID = 7245120985437712604L;

		@FieldDescribe("是否推送.")
		private Boolean enable = true;
		@FieldDescribe("发送条件, 为空表示全部发送.")
		private String condition;
		@FieldDescribe("单独设置的模板, 为空使用默认模板.")
		private JsonObject template;

		public boolean isEnable() {
			return BooleanUtils.isNotFalse(enable);
		}

		public void setEnable(Boolean enable) {
			this.enable = enable;
		}

		public String getCondition() {
			return StringUtils.trimToEmpty(condition);
		}

		public void setCondition(String condition) {
			this.condition = condition;
		}

		public JsonObject getTemplate() {
			return template;
		}

		public void setTemplate(JsonObject template) {
			this.template = template;
		}
	}

}

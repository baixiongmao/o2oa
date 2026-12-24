package com.x.jpush.assemble.control.channel;

import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.graalvm.polyglot.Source;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.message.MessageConnector;
import com.x.base.core.project.scripting.GraalvmScriptingFactory;
import com.x.jpush.assemble.control.channel.TemplateEngine.Escape;

/**
 * 按模板生成发给 Telegram 和 FCM 的内容.
 * <p>
 * 模板有三种方式: visual 页面填写, json 直接写接口参数, script 用脚本返回接口参数. 前两种都是先组成 json 结构, 再逐个替换其中的文本,
 * 所以消息内容中的引号、换行不会破坏结构.
 */
public class PayloadBuilder {

	static final String MODE_JSON = "json";
	static final String MODE_SCRIPT = "script";

	private static final String MODE = "mode";
	private static final String METHOD = "method";

	private PayloadBuilder() {
		// nothing
	}

	/** Telegram: {"method":"sendMessage", 其余为接口参数}, 不含 chat_id. */
	public static JsonObject telegram(JsonObject template, JsonObject variables) throws Exception {
		JsonObject payload;
		String mode = string(template, MODE);
		if (MODE_SCRIPT.equals(mode)) {
			payload = script(template, variables);
		} else {
			JsonObject source = MODE_JSON.equals(mode) ? parse(string(template, MODE_JSON)) : telegramVisual(template);
			payload = render(source, variables, telegramEscape(string(source, "parse_mode"))).getAsJsonObject();
		}
		payload.remove("chat_id");
		cleanButtons(payload);
		if (StringUtils.isBlank(string(payload, METHOD))) {
			payload.addProperty(METHOD, payload.has("photo") ? "sendPhoto" : "sendMessage");
		}
		if (!string(payload, METHOD).matches("send[A-Za-z]{3,30}")) {
			throw new TemplateException("method 只能使用 Telegram 的 send 系列接口");
		}
		if ("sendMessage".equals(string(payload, METHOD)) && StringUtils.isBlank(string(payload, "text"))) {
			throw new TemplateException("消息正文为空");
		}
		return payload;
	}

	/** FCM: HTTP v1 接口的 message 对象, 不含 token. */
	public static JsonObject fcm(JsonObject template, JsonObject variables) throws Exception {
		JsonObject payload;
		String mode = string(template, MODE);
		if (MODE_SCRIPT.equals(mode)) {
			payload = script(template, variables);
		} else {
			payload = render(MODE_JSON.equals(mode) ? parse(string(template, MODE_JSON)) : fcmVisual(template),
					variables, Escape.NONE).getAsJsonObject();
		}
		if (payload.has("message") && payload.get("message").isJsonObject()) {
			payload = payload.getAsJsonObject("message");
		}
		payload.remove("token");
		payload.remove("topic");
		payload.remove("condition");
		// FCM 要求 data 的值全部是字符串
		if (payload.has("data") && payload.get("data").isJsonObject()) {
			JsonObject data = new JsonObject();
			for (Map.Entry<String, JsonElement> en : payload.getAsJsonObject("data").entrySet()) {
				data.addProperty(en.getKey(), TemplateEngine.text(en.getValue()));
			}
			payload.add("data", data);
		}
		if (!payload.has("notification") && !payload.has("data")) {
			throw new TemplateException("通知标题、正文和附加数据不能全部为空");
		}
		return payload;
	}

	private static JsonObject telegramVisual(JsonObject template) {
		JsonObject o = new JsonObject();
		String image = string(template, "image");
		if (StringUtils.isNotBlank(image)) {
			// 图片地址渲染后为空时会被去掉, 自动变成普通文字消息, 见 render
			o.addProperty("photo", image);
		}
		o.addProperty("text", string(template, "text"));
		String parseMode = StringUtils.defaultIfBlank(string(template, "parseMode"), "HTML");
		if (!"none".equalsIgnoreCase(parseMode)) {
			o.addProperty("parse_mode", parseMode);
		}
		if (bool(template, "silent")) {
			o.addProperty("disable_notification", true);
		}
		if (bool(template, "protect")) {
			o.addProperty("protect_content", true);
		}
		if (bool(template, "disablePreview")) {
			JsonObject preview = new JsonObject();
			preview.addProperty("is_disabled", true);
			o.add("link_preview_options", preview);
		}
		JsonArray rows = new JsonArray();
		for (JsonElement element : array(template, "buttons")) {
			JsonObject source = element.getAsJsonObject();
			JsonObject button = new JsonObject();
			button.addProperty("text", string(source, "text"));
			button.addProperty("url", string(source, "url"));
			if (rows.size() == 0 || !bool(source, "sameRow")) {
				rows.add(new JsonArray());
			}
			rows.get(rows.size() - 1).getAsJsonArray().add(button);
		}
		if (rows.size() > 0) {
			JsonObject markup = new JsonObject();
			markup.add("inline_keyboard", rows);
			o.add("reply_markup", markup);
		}
		return o;
	}

	private static JsonObject fcmVisual(JsonObject template) {
		JsonObject o = new JsonObject();
		boolean dataOnly = bool(template, "dataOnly");
		JsonObject data = new JsonObject();
		for (JsonElement element : array(template, "data")) {
			JsonObject item = element.getAsJsonObject();
			if (StringUtils.isNotBlank(string(item, "key"))) {
				data.addProperty(string(item, "key").trim(), string(item, "value"));
			}
		}
		JsonObject content = dataOnly ? data : new JsonObject();
		copy(template, "title", content, "title");
		copy(template, "body", content, "body");
		copy(template, "image", content, "image");
		if (!dataOnly) {
			o.add("notification", content);
		}
		o.add("data", data);

		JsonObject android = new JsonObject();
		android.addProperty("priority", "normal".equals(string(template, "priority")) ? "NORMAL" : "HIGH");
		if (StringUtils.isNumeric(string(template, "ttl"))) {
			android.addProperty("ttl", string(template, "ttl") + "s");
		}
		copy(template, "collapseKey", android, "collapse_key");
		JsonObject aps = new JsonObject();
		if (dataOnly) {
			aps.addProperty("content-available", 1);
		} else {
			JsonObject notification = new JsonObject();
			copy(template, "channelId", notification, "channel_id");
			copy(template, "sound", notification, "sound");
			copy(template, "icon", notification, "icon");
			copy(template, "color", notification, "color");
			copy(template, "tag", notification, "tag");
			copy(template, "clickAction", notification, "click_action");
			android.add("notification", notification);
			aps.addProperty("sound", StringUtils.defaultIfBlank(string(template, "sound"), "default"));
			copy(template, "category", aps, "category");
			copy(template, "threadId", aps, "thread-id");
			if (StringUtils.isNotBlank(string(template, "badge"))) {
				String badge = string(template, "badge").trim();
				if (StringUtils.isNumeric(badge)) {
					aps.addProperty("badge", Integer.valueOf(badge));
				} else {
					aps.addProperty("badge", badge.endsWith("}}") && !badge.contains("number")
							? badge.substring(0, badge.length() - 2) + " | number}}"
							: badge);
				}
			}
		}
		o.add("android", android);
		JsonObject headers = new JsonObject();
		headers.addProperty("apns-priority",
				dataOnly || "normal".equals(string(template, "priority")) ? "5" : "10");
		copy(template, "collapseKey", headers, "apns-collapse-id");
		JsonObject payload = new JsonObject();
		payload.add("aps", aps);
		JsonObject apns = new JsonObject();
		apns.add("headers", headers);
		apns.add("payload", payload);
		o.add("apns", apns);
		return o;
	}

	/** 逐个替换文本. 模板写了内容但替换后为空的字段会去掉, 空对象和空数组也会去掉. */
	private static JsonElement render(JsonElement source, JsonObject variables, Escape escape)
			throws TemplateException {
		if (source.isJsonObject()) {
			JsonObject o = new JsonObject();
			for (Map.Entry<String, JsonElement> en : source.getAsJsonObject().entrySet()) {
				boolean content = "text".equals(en.getKey()) || "caption".equals(en.getKey());
				JsonElement value = render(en.getValue(), variables,
						en.getValue().isJsonPrimitive() && !content ? Escape.NONE : escape);
				if (!empty(value)) {
					o.add(en.getKey(), value);
				}
			}
			// 有图片时正文是图片说明
			if (o.has("photo") && !o.has("caption") && o.has("text")) {
				o.add("caption", o.remove("text"));
			}
			return o;
		}
		if (source.isJsonArray()) {
			JsonArray array = new JsonArray();
			for (JsonElement item : source.getAsJsonArray()) {
				JsonElement value = render(item, variables, escape);
				if (!empty(value)) {
					array.add(value);
				}
			}
			return array;
		}
		if (source.isJsonPrimitive() && source.getAsJsonPrimitive().isString()) {
			JsonElement single = TemplateEngine.single(source.getAsString(), variables);
			return single != null ? single
					: new JsonPrimitive(new TemplateEngine(escape).render(source.getAsString(), variables));
		}
		return source;
	}

	private static boolean empty(JsonElement value) {
		return value.isJsonNull() || (value.isJsonObject() && value.getAsJsonObject().size() == 0)
				|| (value.isJsonArray() && value.getAsJsonArray().size() == 0)
				|| (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
						&& StringUtils.isBlank(value.getAsString()));
	}

	/** 按钮文字是普通文本, 不支持格式; 没有文字或没有动作的按钮去掉. */
	private static void cleanButtons(JsonObject payload) {
		if (!payload.has("reply_markup") || !payload.get("reply_markup").isJsonObject()) {
			return;
		}
		JsonObject markup = payload.getAsJsonObject("reply_markup");
		if (!markup.has("inline_keyboard") || !markup.get("inline_keyboard").isJsonArray()) {
			return;
		}
		JsonArray rows = new JsonArray();
		for (JsonElement row : markup.getAsJsonArray("inline_keyboard")) {
			JsonArray buttons = new JsonArray();
			if (row.isJsonArray()) {
				for (JsonElement button : row.getAsJsonArray()) {
					if (button.isJsonObject() && button.getAsJsonObject().has("text")
							&& button.getAsJsonObject().size() > 1) {
						buttons.add(button);
					}
				}
			}
			if (buttons.size() > 0) {
				rows.add(buttons);
			}
		}
		if (rows.size() == 0) {
			payload.remove("reply_markup");
		} else {
			markup.add("inline_keyboard", rows);
		}
	}

	private static Escape telegramEscape(String parseMode) {
		if ("HTML".equalsIgnoreCase(parseMode)) {
			return Escape.HTML;
		}
		return StringUtils.startsWithIgnoreCase(parseMode, "Markdown") ? Escape.MARKDOWN : Escape.NONE;
	}

	private static JsonObject parse(String text) throws TemplateException {
		try {
			JsonElement element = JsonParser.parseString(StringUtils.defaultIfBlank(text, "null"));
			if (element.isJsonObject()) {
				return element.getAsJsonObject();
			}
		} catch (JsonParseException e) {
			throw new TemplateException("json 格式有误: " + StringUtils.substringAfter(e.getMessage(), ": "));
		}
		throw new TemplateException("json 模板必须是一个对象 {...}");
	}

	/** 脚本中可以使用变量 message, 返回接口参数对象. */
	private static JsonObject script(JsonObject template, JsonObject variables) throws TemplateException {
		String text = string(template, MODE_SCRIPT);
		if (StringUtils.isBlank(text)) {
			throw new TemplateException("脚本为空");
		}
		JsonElement result;
		try {
			Source source = GraalvmScriptingFactory
					.functionalization("const message = JSON.parse(java_message);\n" + text);
			GraalvmScriptingFactory.Bindings bindings = new GraalvmScriptingFactory.Bindings()
					.putMember(GraalvmScriptingFactory.BINDING_NAME_SERVICE_MESSAGE, XGsonBuilder.toJson(variables));
			result = GraalvmScriptingFactory.eval(source, bindings);
		} catch (Exception e) {
			throw new TemplateException("脚本执行出错: " + e.getMessage());
		}
		if (result == null || !result.isJsonObject()) {
			throw new TemplateException("脚本必须用 return 返回一个对象");
		}
		return result.getAsJsonObject();
	}

	private static void copy(JsonObject from, String name, JsonObject to, String target) {
		String value = string(from, name);
		if (StringUtils.isNotBlank(value)) {
			to.addProperty(target, value);
		}
	}

	static String string(JsonObject o, String name) {
		JsonElement value = o == null ? null : o.get(name);
		return value == null || !value.isJsonPrimitive() ? "" : TemplateEngine.text(value);
	}

	private static boolean bool(JsonObject o, String name) {
		return "true".equals(string(o, name));
	}

	private static JsonArray array(JsonObject o, String name) {
		JsonArray result = new JsonArray();
		JsonElement value = o.get(name);
		if (value != null && value.isJsonArray()) {
			value.getAsJsonArray().forEach(item -> {
				if (item.isJsonObject()) {
					result.add(item);
				}
			});
		}
		return result;
	}

	/** 系统自带的模板. */
	public static JsonObject defaultTemplate(String channel) {
		String text;
		if (MessageConnector.CONSUME_TELEGRAM.equals(channel)) {
			text = "{\"mode\":\"visual\",\"parseMode\":\"HTML\",\"text\":\"<b>{{title}}</b>"
					+ "{{#if body.processName}}\\n流程：{{body.processName}}{{/if}}"
					+ "{{#if body.activityName}}\\n环节：{{body.activityName}}{{/if}}"
					+ "{{#if body.creatorPerson}}\\n发起人：{{body.creatorPerson | name}}{{/if}}"
					+ "{{#if body.startTime}}\\n时间：{{body.startTime | date:\\\"yyyy-MM-dd HH:mm\\\"}}{{/if}}\","
					+ "\"disablePreview\":true,\"buttons\":[{\"text\":\"手机打开\",\"url\":\"{{mobileLink}}\"},"
					+ "{\"text\":\"电脑打开\",\"url\":\"{{link}}\",\"sameRow\":true}]}";
		} else {
			text = "{\"mode\":\"visual\",\"title\":\"{{body.processName | default:\\\"O2OA\\\"}}\","
					+ "\"body\":\"{{title | truncate:200}}\",\"priority\":\"high\",\"sound\":\"default\","
					+ "\"data\":[{\"key\":\"type\",\"value\":\"{{type}}\"},{\"key\":\"title\",\"value\":\"{{title | truncate:200}}\"},"
					+ "{\"key\":\"id\",\"value\":\"{{body.id}}\"},{\"key\":\"work\",\"value\":\"{{body.work}}\"},"
					+ "{\"key\":\"link\",\"value\":\"{{mobileLink}}\"}]}";
		}
		return JsonParser.parseString(text).getAsJsonObject();
	}

}

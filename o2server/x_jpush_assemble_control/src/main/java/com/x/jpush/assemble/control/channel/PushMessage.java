package com.x.jpush.assemble.control.channel;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.gson.XGsonBuilder;

/** 等待推送的一条 O2OA 消息. */
public class PushMessage extends GsonPropertyObject {

	private static final long serialVersionUID = 6627405195173206318L;

	@FieldDescribe("消息类型")
	private String type;
	@FieldDescribe("接收人")
	private String person;
	@FieldDescribe("标题")
	private String title;
	@FieldDescribe("消息内容, json 对象或 json 文本")
	private JsonElement body;
	@FieldDescribe("接收人的语言, 例如 zh-cn, en")
	private String lang;

	/** 模板中可以使用的全部变量. */
	public JsonObject variables(String webUrl) {
		JsonObject o = new JsonObject();
		o.addProperty("type", StringUtils.defaultString(type));
		o.addProperty("person", StringUtils.defaultString(person));
		o.addProperty("title", StringUtils.defaultString(title));
		o.addProperty("lang", PersonLanguage.normalize(lang));
		JsonElement content = content();
		o.add("body", content);
		o.addProperty("webUrl", webUrl);
		o.addProperty("now", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
		o.addProperty("link", link(webUrl, content, false));
		o.addProperty("mobileLink", link(webUrl, content, true));
		return o;
	}

	private JsonElement content() {
		if (body == null || body.isJsonNull()) {
			return new JsonObject();
		}
		if (body.isJsonPrimitive() && body.getAsJsonPrimitive().isString()) {
			try {
				JsonElement parsed = XGsonBuilder.instance().fromJson(body.getAsString(), JsonElement.class);
				if (parsed != null && (parsed.isJsonObject() || parsed.isJsonArray())) {
					return parsed;
				}
			} catch (JsonParseException e) {
				// 不是 json, 按普通文本处理
			}
		}
		return body;
	}

	/** 打开待办、待阅或文档的地址, 其他消息打开首页. */
	private String link(String webUrl, JsonElement content, boolean mobile) {
		if (StringUtils.isBlank(webUrl)) {
			return "";
		}
		String desktop = webUrl + "/x_desktop/";
		String page = value(content, "openPageUrl");
		if (StringUtils.startsWithAny(page, "http://", "https://")) {
			return page;
		}
		if (StringUtils.isNotBlank(page)) {
			return desktop + StringUtils.stripStart(page, "/");
		}
		if (StringUtils.startsWith(type, "cms_")) {
			String id = value(content, "id");
			if (StringUtils.isNotBlank(id)) {
				return desktop + (mobile ? "cmsdocMobile.html?id=" : "cmsdoc.html?documentId=") + encode(id);
			}
		}
		String work = value(content, "work");
		if (StringUtils.isNotBlank(work)) {
			return desktop + (mobile ? "workmobilewithaction.html?workid=" : "work.html?workid=") + encode(work);
		}
		String completed = value(content, "workCompleted");
		if (StringUtils.isNotBlank(completed)) {
			return desktop + (mobile ? "workmobilewithaction.html?workid=" : "work.html?workCompletedId=")
					+ encode(completed);
		}
		return desktop + "index.html";
	}

	private static String value(JsonElement content, String name) {
		if (content.isJsonObject() && content.getAsJsonObject().has(name)
				&& content.getAsJsonObject().get(name).isJsonPrimitive()) {
			return content.getAsJsonObject().get(name).getAsString();
		}
		return "";
	}

	private static String encode(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8);
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getPerson() {
		return person;
	}

	public void setPerson(String person) {
		this.person = person;
	}

	public String getLang() {
		return lang;
	}

	public void setLang(String lang) {
		this.lang = lang;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public JsonElement getBody() {
		return body;
	}

	public void setBody(JsonElement body) {
		this.body = body;
	}

}

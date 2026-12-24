package com.x.jpush.assemble.control.channel;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.gson.XGsonBuilder;

/** Firebase Cloud Messaging HTTP v1. */
class FcmClient {

	static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
	static final String SEND_URL = "https://fcm.googleapis.com/v1/projects/%s/messages:send";
	private static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
	private static final int READ_TIMEOUT = 20000;

	/** 访问令牌有效期一小时, 服务账号不变时重复使用 */
	private static String accessToken;
	private static String accessTokenOwner;
	private static long accessTokenExpire;

	private final PushChannels config;
	private final JsonObject account;
	private final String tokenUrl;
	private final String sendUrl;

	FcmClient(PushChannels config) throws TemplateException {
		this(config, TOKEN_URL, SEND_URL);
	}

	FcmClient(PushChannels config, String tokenUrl, String sendUrl) throws TemplateException {
		this.config = config;
		this.account = account(config.getFcm().getServiceAccount());
		this.tokenUrl = tokenUrl;
		this.sendUrl = sendUrl;
	}

	/** 检查并解析服务账号. */
	static JsonObject account(String text) throws TemplateException {
		if (StringUtils.isBlank(text)) {
			throw new TemplateException("没有填写 Firebase 服务账号");
		}
		try {
			JsonElement element = JsonParser.parseString(text);
			if (element.isJsonObject()) {
				JsonObject o = element.getAsJsonObject();
				if (PayloadBuilder.string(o, "project_id").matches("[A-Za-z0-9:._-]+")
						&& StringUtils.isNotBlank(PayloadBuilder.string(o, "client_email"))
						&& PayloadBuilder.string(o, "private_key").contains("PRIVATE KEY")) {
					return o;
				}
			}
		} catch (JsonParseException e) {
			// 下面统一提示
		}
		throw new TemplateException("Firebase 服务账号内容不对, 请粘贴完整的 json 文件内容");
	}

	static class Reply {

		final int status;
		final JsonObject json;

		Reply(int status, JsonObject json) {
			this.status = status;
			this.json = json;
		}

		boolean ok() {
			return status == 200;
		}

		private JsonObject error() {
			return json.has("error") && json.get("error").isJsonObject() ? json.getAsJsonObject("error")
					: new JsonObject();
		}

		/** App 已卸载或 token 已失效. */
		boolean gone() {
			return status == 404 && json.toString().contains("UNREGISTERED");
		}

		boolean retry() {
			return status == 429 || status >= 500;
		}

		String description() {
			return StringUtils.defaultIfBlank(PayloadBuilder.string(error(), "message"), "HTTP " + status);
		}
	}

	Reply send(String token, JsonObject payload) throws Exception {
		JsonObject message = payload.deepCopy();
		message.addProperty("token", token);
		JsonObject body = new JsonObject();
		body.add("message", message);
		Reply reply = post(body);
		if (reply.status == 401) {
			clear();
			reply = post(body);
		}
		return reply;
	}

	private Reply post(JsonObject body) throws Exception {
		HttpSender.Response response = HttpSender.post(config.getProxy(),
				String.format(sendUrl, PayloadBuilder.string(account, "project_id")), "application/json; charset=utf-8",
				XGsonBuilder.instance().toJson(body), "Bearer " + token(), READ_TIMEOUT);
		return new Reply(response.status, response.json());
	}

	String projectId() {
		return PayloadBuilder.string(account, "project_id");
	}

	private static synchronized void clear() {
		accessToken = null;
	}

	/** 用服务账号换取访问令牌. */
	String token() throws Exception {
		synchronized (FcmClient.class) {
			String owner = PayloadBuilder.string(account, "client_email")
					+ PayloadBuilder.string(account, "private_key_id");
			if (accessToken != null && owner.equals(accessTokenOwner)
					&& System.currentTimeMillis() < accessTokenExpire) {
				return accessToken;
			}
			HttpSender.Response response = HttpSender.post(config.getProxy(), tokenUrl,
					"application/x-www-form-urlencoded",
					"grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer",
							StandardCharsets.UTF_8) + "&assertion=" + assertion(),
					null, READ_TIMEOUT);
			JsonObject json = response.json();
			String token = PayloadBuilder.string(json, "access_token");
			if (response.status != 200 || StringUtils.isBlank(token)) {
				throw new IOException("获取 Google 访问令牌失败: " + StringUtils.defaultIfBlank(
						PayloadBuilder.string(json, "error_description"), "HTTP " + response.status));
			}
			String expires = PayloadBuilder.string(json, "expires_in");
			accessToken = token;
			accessTokenOwner = owner;
			accessTokenExpire = System.currentTimeMillis()
					+ (StringUtils.isNumeric(expires) ? Long.parseLong(expires) - 300 : 3000) * 1000;
			return token;
		}
	}

	private String assertion() throws Exception {
		long now = System.currentTimeMillis() / 1000;
		JsonObject claims = new JsonObject();
		claims.addProperty("iss", PayloadBuilder.string(account, "client_email"));
		claims.addProperty("scope", SCOPE);
		claims.addProperty("aud", TOKEN_URL);
		claims.addProperty("iat", now);
		claims.addProperty("exp", now + 3600);
		String content = base64("{\"alg\":\"RS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8)) + "."
				+ base64(claims.toString().getBytes(StandardCharsets.UTF_8));
		String key = PayloadBuilder.string(account, "private_key").replaceAll("-----[A-Z ]+-----", "")
				.replaceAll("\\s", "");
		Signature signature = Signature.getInstance("SHA256withRSA");
		try {
			signature.initSign(KeyFactory.getInstance("RSA")
					.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(key))));
		} catch (Exception e) {
			throw new TemplateException("Firebase 服务账号中的私钥无法使用, 请重新下载");
		}
		signature.update(content.getBytes(StandardCharsets.UTF_8));
		return content + "." + base64(signature.sign());
	}

	private static String base64(byte[] bytes) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}

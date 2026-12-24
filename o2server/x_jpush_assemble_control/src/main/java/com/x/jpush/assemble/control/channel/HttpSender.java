package com.x.jpush.assemble.control.channel;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.ChallengeState;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.AuthCache;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.impl.auth.BasicScheme;
import org.apache.http.impl.client.BasicAuthCache;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.x.base.core.project.config.PushChannels;

/** 经过代理访问外网接口. */
class HttpSender {

	private static final int CONNECT_TIMEOUT = 10000;

	private HttpSender() {
		// nothing
	}

	static class Response {

		final int status;
		final String text;

		Response(int status, String text) {
			this.status = status;
			this.text = text;
		}

		JsonObject json() {
			try {
				JsonElement element = JsonParser.parseString(text);
				return element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
			} catch (JsonParseException e) {
				return new JsonObject();
			}
		}
	}

	static Response post(PushChannels.Proxy proxy, String url, String contentType, String body, String authorization,
			int readTimeout) throws IOException {
		if (PushChannels.Proxy.TYPE_HTTP.equals(proxy.getType())) {
			return httpProxy(proxy, url, contentType, body, authorization, readTimeout);
		}
		HttpURLConnection connection = open(proxy, url);
		try {
			connection.setConnectTimeout(CONNECT_TIMEOUT);
			connection.setReadTimeout(readTimeout);
			connection.setInstanceFollowRedirects(false);
			connection.setRequestMethod("POST");
			connection.setDoOutput(true);
			connection.setRequestProperty("Content-Type", contentType);
			if (authorization != null) {
				connection.setRequestProperty("Authorization", authorization);
			}
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			connection.setFixedLengthStreamingMode(bytes.length);
			try (OutputStream output = connection.getOutputStream()) {
				output.write(bytes);
			}
			int status = connection.getResponseCode();
			try (InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
				return new Response(status, input == null ? "" : IOUtils.toString(input, StandardCharsets.UTF_8));
			}
		} catch (IOException e) {
			throw safe(e, url);
		} finally {
			connection.disconnect();
		}
	}

	private static HttpURLConnection open(PushChannels.Proxy config, String url) throws IOException {
		URL target = new URL(url);
		if (PushChannels.Proxy.TYPE_NONE.equals(config.getType())) {
			return (HttpURLConnection) target.openConnection();
		}
		check(config);
		return (HttpURLConnection) target.openConnection(
				new Proxy(Proxy.Type.SOCKS, new InetSocketAddress(config.getHost(), config.getPort())));
	}

	/** JDK 自带的客户端访问 https 时不会发送代理密码, 所以 http 代理使用 HttpClient. */
	private static Response httpProxy(PushChannels.Proxy config, String url, String contentType, String body,
			String authorization, int readTimeout) throws IOException {
		check(config);
		HttpHost host = new HttpHost(config.getHost(), config.getPort());
		CredentialsProvider credentials = new BasicCredentialsProvider();
		HttpClientContext context = HttpClientContext.create();
		if (StringUtils.isNotBlank(config.getUsername())) {
			credentials.setCredentials(new AuthScope(host),
					new UsernamePasswordCredentials(config.getUsername(), config.getPassword()));
			// 第一次请求就带上密码, 不等代理要求
			AuthCache cache = new BasicAuthCache();
			cache.put(host, new BasicScheme(ChallengeState.PROXY));
			context.setAuthCache(cache);
		}
		HttpPost post = new HttpPost(url);
		post.setConfig(RequestConfig.custom().setProxy(host).setConnectTimeout(CONNECT_TIMEOUT)
				.setConnectionRequestTimeout(CONNECT_TIMEOUT).setSocketTimeout(readTimeout).setRedirectsEnabled(false)
				.build());
		post.setHeader("Content-Type", contentType);
		if (authorization != null) {
			post.setHeader("Authorization", authorization);
		}
		post.setEntity(new ByteArrayEntity(body.getBytes(StandardCharsets.UTF_8)));
		try (CloseableHttpClient client = HttpClients.custom().setDefaultCredentialsProvider(credentials)
				.disableAutomaticRetries().build(); CloseableHttpResponse response = client.execute(post, context)) {
			int status = response.getStatusLine().getStatusCode();
			if (status == 407) {
				throw new IOException("代理的用户名或密码不正确");
			}
			return new Response(status, response.getEntity() == null ? ""
					: EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw safe(e, url);
		}
	}

	private static void check(PushChannels.Proxy config) throws IOException {
		if (StringUtils.isBlank(config.getHost()) || config.getPort() <= 0) {
			throw new IOException("代理的主机或端口没有填写");
		}
	}

	/** 异常信息中可能带有完整地址, Telegram 的地址里包含 token, 不能写进日志. */
	private static IOException safe(IOException e, String url) {
		String host = URI.create(url).getHost();
		return new IOException("访问 " + host + " 失败: " + e.getClass().getSimpleName() + " "
				+ StringUtils.replace(StringUtils.defaultString(e.getMessage()), url, host));
	}

}

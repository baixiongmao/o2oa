package com.x.jpush.assemble.control.channel;

import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.message.MessageConnector;

/** 保存前的检查和连接测试. */
public class ChannelCheck {

	private ChannelCheck() {
		// nothing
	}

	/** 连接测试, 成功返回机器人名称或项目名称. */
	public static String connect(PushChannels config, String channel) throws Exception {
		if (MessageConnector.CONSUME_TELEGRAM.equals(channel)) {
			return "@" + TelegramPoller.username(new TelegramClient(config));
		}
		FcmClient client = new FcmClient(config);
		client.token();
		return client.projectId();
	}

	public static String projectId(PushChannels config) {
		try {
			return new FcmClient(config).projectId();
		} catch (TemplateException e) {
			return "";
		}
	}

	public static void serviceAccount(String text) throws TemplateException {
		FcmClient.account(text);
	}

	public static String warning(String channel, com.google.gson.JsonObject payload) {
		if (MessageConnector.CONSUME_TELEGRAM.equals(channel)) {
			return TelegramClient.warning(payload);
		}
		return payload.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 4000
				? "内容超过 FCM 的 4KB 上限, 请用 truncate 缩短"
				: "";
	}

}

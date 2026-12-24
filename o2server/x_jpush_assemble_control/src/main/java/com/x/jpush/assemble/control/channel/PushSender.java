package com.x.jpush.assemble.control.channel;

import java.io.IOException;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonObject;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.message.MessageConnector;
import com.x.jpush.core.entity.PushDevice;

/** 把一条消息推送给接收人. */
public class PushSender {

	private static final Logger LOGGER = LoggerFactory.getLogger(PushSender.class);

	private PushSender() {
		// nothing
	}

	/** 按配置发送. */
	public static SendResult send(String channel, PushMessage message) throws Exception {
		PushChannels config = PushChannels.current();
		PushChannels.Channel o = config.channel(channel);
		if (o == null || !o.isEnable()) {
			return new SendResult(SendResult.SKIP, "推送通道没有启用");
		}
		if (DeviceStore.listByPerson(channel, message.getPerson()).isEmpty()) {
			return new SendResult(SendResult.SKIP, "接收人没有绑定");
		}
		message.setLang(PersonLanguage.get(message.getPerson()));
		PushChannels.Event event = o.getEvents().get(message.getType());
		try {
			if (event != null && !TemplateEngine.test(event.getCondition(), message.variables(config.getWebUrl()))) {
				return new SendResult(SendResult.SKIP, "不满足发送条件");
			}
			return send(config, channel, template(o, channel, message.getType()), message);
		} catch (TemplateException e) {
			LOGGER.warn("{} 推送模板有误, 消息类型: {}, {}", channel, message.getType(), e.getMessage());
			return new SendResult(SendResult.ERROR, e.getMessage());
		}
	}

	/** 单独设置的模板优先, 其次是默认模板, 最后是系统自带的模板. */
	private static JsonObject template(PushChannels.Channel channel, String name, String type) {
		PushChannels.Event event = channel.getEvents().get(type);
		if (event != null && event.getTemplate() != null) {
			return event.getTemplate();
		}
		return channel.getDefaultTemplate() != null ? channel.getDefaultTemplate()
				: PayloadBuilder.defaultTemplate(name);
	}

	/** 用指定模板发送. */
	public static SendResult send(PushChannels config, String channel, JsonObject template, PushMessage message)
			throws Exception {
		List<PushDevice> devices = DeviceStore.listByPerson(channel, message.getPerson());
		if (devices.isEmpty()) {
			return new SendResult(SendResult.SKIP, "接收人没有绑定");
		}
		JsonObject payload = payload(config, channel, template, message);
		int success = 0;
		boolean retry = false;
		String error = "";
		for (PushDevice device : devices) {
			try {
				String reason = MessageConnector.CONSUME_TELEGRAM.equals(channel)
						? telegram(config, device, payload)
						: fcm(config, device, payload);
				if (StringUtils.startsWith(reason, "+")) {
					success++;
					reason = reason.substring(1);
				}
				error = StringUtils.defaultIfBlank(reason, error);
			} catch (RetryException | IOException e) {
				retry = true;
				error = e.getMessage();
			}
		}
		if (success > 0) {
			return new SendResult(SendResult.SUCCESS, error);
		}
		LOGGER.warn("{} 推送失败, 接收人: {}, 原因: {}", channel, message.getPerson(), error);
		return new SendResult(retry ? SendResult.RETRY : SendResult.ERROR, error);
	}

	public static JsonObject payload(PushChannels config, String channel, JsonObject template, PushMessage message)
			throws Exception {
		JsonObject variables = message.variables(config.getWebUrl());
		return MessageConnector.CONSUME_TELEGRAM.equals(channel) ? PayloadBuilder.telegram(template, variables)
				: PayloadBuilder.fcm(template, variables);
	}

	/** 成功返回以 + 开头的说明, 失败返回原因. */
	private static String telegram(PushChannels config, PushDevice device, JsonObject payload) throws Exception {
		TelegramClient.Reply reply = new TelegramClient(config).send(device.getDeviceId(), payload);
		if (reply.ok()) {
			return "+" + PayloadBuilder.string(reply.json, "description");
		}
		if (reply.gone()) {
			DeviceStore.unbind(MessageConnector.CONSUME_TELEGRAM, null, device.getDeviceId());
			return "对方停用了机器人, 已自动解除绑定";
		}
		if (reply.status == 429 || reply.status >= 500) {
			throw new RetryException(reply.description());
		}
		return reply.description();
	}

	private static String fcm(PushChannels config, PushDevice device, JsonObject payload) throws Exception {
		FcmClient.Reply reply = new FcmClient(config).send(device.getDeviceId(), payload);
		if (reply.ok()) {
			return "+";
		}
		if (reply.gone()) {
			DeviceStore.unbind(MessageConnector.CONSUME_FCM, null, device.getDeviceId());
			return "设备 token 已失效, 已自动删除";
		}
		if (reply.retry()) {
			throw new RetryException(reply.description());
		}
		return reply.description();
	}

	private static class RetryException extends Exception {

		private static final long serialVersionUID = 1719260573301184542L;

		RetryException(String message) {
			super(message);
		}
	}

}

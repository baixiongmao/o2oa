package com.x.jpush.assemble.control.jaxrs.pushchannel;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonObject;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.message.MessageConnector;
import com.x.jpush.assemble.control.channel.ChannelCheck;
import com.x.jpush.assemble.control.channel.DeviceStore;
import com.x.jpush.assemble.control.channel.PayloadBuilder;
import com.x.jpush.assemble.control.channel.TelegramPoller;

class ActionGetConfig extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson) throws Exception {
		checkManager(effectivePerson);
		ActionResult<Wo> result = new ActionResult<>();
		PushChannels current = PushChannels.current();
		// 复制一份再去掉密钥, 密钥不返回给页面
		PushChannels config = XGsonBuilder.instance().fromJson(XGsonBuilder.toJson(current), PushChannels.class);
		config.getTelegram().setBotToken("");
		config.getFcm().setServiceAccount("");
		config.getProxy().setPassword("");
		Wo wo = new Wo();
		wo.setConfig(config);
		wo.setBotTokenExists(StringUtils.isNotBlank(current.getTelegram().getBotToken()));
		wo.setServiceAccountExists(StringUtils.isNotBlank(current.getFcm().getServiceAccount()));
		wo.setProxyPasswordExists(StringUtils.isNotBlank(current.getProxy().getPassword()));
		wo.setProjectId(ChannelCheck.projectId(current));
		wo.setBotUsername(TelegramPoller.botUsername());
		wo.setTelegramError(TelegramPoller.lastError());
		wo.setTelegramCount(DeviceStore.count(MessageConnector.CONSUME_TELEGRAM));
		wo.setFcmCount(DeviceStore.count(MessageConnector.CONSUME_FCM));
		wo.setTelegramTemplate(PayloadBuilder.defaultTemplate(MessageConnector.CONSUME_TELEGRAM));
		wo.setFcmTemplate(PayloadBuilder.defaultTemplate(MessageConnector.CONSUME_FCM));
		result.setData(wo);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 3398502210846157093L;

		@FieldDescribe("配置, 不含密钥")
		private PushChannels config;
		@FieldDescribe("是否已填写机器人 token")
		private Boolean botTokenExists;
		@FieldDescribe("是否已填写服务账号")
		private Boolean serviceAccountExists;
		@FieldDescribe("是否已填写代理密码")
		private Boolean proxyPasswordExists;
		@FieldDescribe("Firebase 项目")
		private String projectId;
		@FieldDescribe("机器人用户名")
		private String botUsername;
		@FieldDescribe("机器人连接错误")
		private String telegramError;
		@FieldDescribe("已绑定 Telegram 的数量")
		private Long telegramCount;
		@FieldDescribe("已登记的 FCM 设备数量")
		private Long fcmCount;
		@FieldDescribe("系统自带的 Telegram 模板")
		private JsonObject telegramTemplate;
		@FieldDescribe("系统自带的 FCM 模板")
		private JsonObject fcmTemplate;

		public PushChannels getConfig() {
			return config;
		}

		public void setConfig(PushChannels config) {
			this.config = config;
		}

		public Boolean getBotTokenExists() {
			return botTokenExists;
		}

		public void setBotTokenExists(Boolean botTokenExists) {
			this.botTokenExists = botTokenExists;
		}

		public Boolean getServiceAccountExists() {
			return serviceAccountExists;
		}

		public void setServiceAccountExists(Boolean serviceAccountExists) {
			this.serviceAccountExists = serviceAccountExists;
		}

		public Boolean getProxyPasswordExists() {
			return proxyPasswordExists;
		}

		public void setProxyPasswordExists(Boolean proxyPasswordExists) {
			this.proxyPasswordExists = proxyPasswordExists;
		}

		public String getProjectId() {
			return projectId;
		}

		public void setProjectId(String projectId) {
			this.projectId = projectId;
		}

		public String getBotUsername() {
			return botUsername;
		}

		public void setBotUsername(String botUsername) {
			this.botUsername = botUsername;
		}

		public String getTelegramError() {
			return telegramError;
		}

		public void setTelegramError(String telegramError) {
			this.telegramError = telegramError;
		}

		public Long getTelegramCount() {
			return telegramCount;
		}

		public void setTelegramCount(Long telegramCount) {
			this.telegramCount = telegramCount;
		}

		public Long getFcmCount() {
			return fcmCount;
		}

		public void setFcmCount(Long fcmCount) {
			this.fcmCount = fcmCount;
		}

		public JsonObject getTelegramTemplate() {
			return telegramTemplate;
		}

		public void setTelegramTemplate(JsonObject telegramTemplate) {
			this.telegramTemplate = telegramTemplate;
		}

		public JsonObject getFcmTemplate() {
			return fcmTemplate;
		}

		public void setFcmTemplate(JsonObject fcmTemplate) {
			this.fcmTemplate = fcmTemplate;
		}
	}

}

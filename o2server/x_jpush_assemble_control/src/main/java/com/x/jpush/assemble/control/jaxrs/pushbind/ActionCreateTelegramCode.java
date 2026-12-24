package com.x.jpush.assemble.control.jaxrs.pushbind;

import com.google.gson.JsonElement;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.jpush.assemble.control.channel.TelegramPoller;
import com.x.jpush.assemble.control.channel.TemplateException;
import org.apache.commons.lang3.StringUtils;

/** 生成绑定链接. */
class ActionCreateTelegramCode extends StandardJaxrsAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		if (!PushChannels.current().getTelegram().isEnable()) {
			throw new TemplateException("Telegram 推送没有启用");
		}
		if (StringUtils.isBlank(TelegramPoller.botUsername())) {
			throw new TemplateException("Telegram 机器人还没有连接成功, 请稍后再试或联系管理员");
		}
		String code = TelegramPoller.createCode(effectivePerson.getDistinguishedName());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setBotUsername(TelegramPoller.botUsername());
		wo.setCommand("/start " + code);
		wo.setUrl("https://t.me/" + TelegramPoller.botUsername() + "?start=" + code);
		result.setData(wo);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = -5082261770934851166L;

		@FieldDescribe("机器人用户名")
		private String botUsername;
		@FieldDescribe("手动绑定时发送给机器人的内容")
		private String command;
		@FieldDescribe("绑定链接")
		private String url;

		public String getBotUsername() {
			return botUsername;
		}

		public void setBotUsername(String botUsername) {
			this.botUsername = botUsername;
		}

		public String getCommand() {
			return command;
		}

		public void setCommand(String command) {
			this.command = command;
		}

		public String getUrl() {
			return url;
		}

		public void setUrl(String url) {
			this.url = url;
		}
	}

}

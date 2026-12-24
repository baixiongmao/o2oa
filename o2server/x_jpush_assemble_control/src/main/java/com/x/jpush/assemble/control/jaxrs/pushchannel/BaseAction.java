package com.x.jpush.assemble.control.jaxrs.pushchannel;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonObject;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.jpush.assemble.control.channel.PayloadBuilder;
import com.x.jpush.assemble.control.channel.PushMessage;
import com.x.jpush.assemble.control.channel.TemplateException;

abstract class BaseAction extends StandardJaxrsAction {

	/** 只有系统管理员可以查看和修改. */
	protected void checkManager(EffectivePerson effectivePerson) throws Exception {
		if (!effectivePerson.isManager()) {
			throw new ExceptionAccessDenied(effectivePerson);
		}
	}

	protected void checkChannel(String channel) throws Exception {
		if (PushChannels.defaultInstance().channel(channel) == null) {
			throw new TemplateException("推送通道不存在: " + channel);
		}
	}

	/** 带模板的消息, 用于预览和测试. */
	public static class TemplateWi extends PushMessage {

		private static final long serialVersionUID = 4483015229770663482L;

		@FieldDescribe("通道: telegram, fcm")
		private String channel;
		@FieldDescribe("模板, 为空使用系统自带的模板")
		private JsonObject template;
		@FieldDescribe("发送条件")
		private String condition;

		public String getChannel() {
			return StringUtils.trimToEmpty(channel);
		}

		public void setChannel(String channel) {
			this.channel = channel;
		}

		public JsonObject getTemplate() {
			return template == null ? PayloadBuilder.defaultTemplate(getChannel()) : template;
		}

		public void setTemplate(JsonObject template) {
			this.template = template;
		}

		public String getCondition() {
			return condition;
		}

		public void setCondition(String condition) {
			this.condition = condition;
		}
	}

}

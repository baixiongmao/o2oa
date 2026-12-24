package com.x.jpush.assemble.control.jaxrs.pushchannel;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.jpush.assemble.control.channel.PushSender;
import com.x.jpush.assemble.control.channel.SendResult;
import com.x.jpush.assemble.control.channel.TemplateEngine;
import com.x.jpush.assemble.control.channel.TemplateException;

/** 测试发送, 只发给当前登录的管理员自己. */
class ActionTest extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		TemplateWi wi = this.convertToWrapIn(jsonElement, TemplateWi.class);
		checkChannel(wi.getChannel());
		PushChannels config = PushChannels.current();
		SendResult sent;
		try {
			// 与正式推送一致, 不满足条件时不发送. 用示例消息原来的接收人判断, 之后再换成管理员自己
			if (TemplateEngine.test(wi.getCondition(), wi.variables(config.getWebUrl()))) {
				wi.setPerson(effectivePerson.getDistinguishedName());
				sent = PushSender.send(config, wi.getChannel(), wi.getTemplate(), wi);
				if (SendResult.SKIP.equals(sent.getStatus())) {
					sent.setMessage("你自己还没有绑定, 测试消息只发给当前登录的人");
				}
			} else {
				sent = new SendResult(SendResult.SKIP, "示例消息不满足发送条件, 正式推送时也不会发送");
			}
		} catch (TemplateException e) {
			sent = new SendResult(SendResult.ERROR, e.getMessage());
		}
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setStatus(sent.getStatus());
		wo.setMessage(StringUtils.defaultString(sent.getMessage()));
		result.setData(wo);
		return result;
	}

	public static class Wo extends SendResult {

		private static final long serialVersionUID = 8290457718856230941L;

	}

}

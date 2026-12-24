package com.x.jpush.assemble.control.jaxrs.pushchannel;

import com.google.gson.JsonElement;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.jpush.assemble.control.channel.PushMessage;
import com.x.jpush.assemble.control.channel.PushSender;
import com.x.jpush.assemble.control.channel.SendResult;

/** 消息服务调用, 按配置推送. */
class ActionSend extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, String channel, JsonElement jsonElement)
			throws Exception {
		if (!effectivePerson.isCipher()) {
			checkManager(effectivePerson);
		}
		checkChannel(channel);
		SendResult sent = PushSender.send(channel, this.convertToWrapIn(jsonElement, PushMessage.class));
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setStatus(sent.getStatus());
		wo.setMessage(sent.getMessage());
		result.setData(wo);
		return result;
	}

	public static class Wo extends SendResult {

		private static final long serialVersionUID = -6011840557283940127L;

	}

}

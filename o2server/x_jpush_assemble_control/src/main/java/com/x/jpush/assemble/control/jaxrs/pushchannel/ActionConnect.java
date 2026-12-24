package com.x.jpush.assemble.control.jaxrs.pushchannel;

import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapString;
import com.x.jpush.assemble.control.channel.ChannelCheck;
import com.x.jpush.assemble.control.channel.TemplateException;

/** 用已保存的配置测试能否连接. */
class ActionConnect extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, String channel) throws Exception {
		checkManager(effectivePerson);
		checkChannel(channel);
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		try {
			wo.setValue(ChannelCheck.connect(PushChannels.current(), channel));
		} catch (java.io.IOException e) {
			throw new TemplateException(e.getMessage());
		}
		result.setData(wo);
		return result;
	}

	public static class Wo extends WrapString {

		private static final long serialVersionUID = 5528840199271463370L;

	}

}

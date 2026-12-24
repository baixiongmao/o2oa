package com.x.jpush.assemble.control.jaxrs.pushbind;

import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.message.MessageConnector;
import com.x.jpush.assemble.control.channel.DeviceStore;

/** 解除 Telegram 绑定. */
class ActionUnbindTelegram extends StandardJaxrsAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson) throws Exception {
		DeviceStore.unbind(MessageConnector.CONSUME_TELEGRAM, effectivePerson.getDistinguishedName(), null);
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 6637015284091357720L;

	}

}

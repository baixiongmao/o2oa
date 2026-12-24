package com.x.jpush.assemble.control.jaxrs.pushbind;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.base.core.project.message.MessageConnector;
import com.x.jpush.assemble.control.channel.DeviceStore;

/** Telegram 绑定状态. */
class ActionGetTelegram extends StandardJaxrsAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson) throws Exception {
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setEnable(PushChannels.current().getTelegram().isEnable());
		wo.setBound(!DeviceStore.listByPerson(MessageConnector.CONSUME_TELEGRAM, effectivePerson.getDistinguishedName())
				.isEmpty());
		result.setData(wo);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 1320957743862104587L;

		@FieldDescribe("是否启用了 Telegram 推送")
		private Boolean enable;
		@FieldDescribe("是否已绑定")
		private Boolean bound;

		public Boolean getEnable() {
			return enable;
		}

		public void setEnable(Boolean enable) {
			this.enable = enable;
		}

		public Boolean getBound() {
			return bound;
		}

		public void setBound(Boolean bound) {
			this.bound = bound;
		}
	}

}

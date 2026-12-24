package com.x.jpush.assemble.control.jaxrs.pushbind;

import com.google.gson.JsonElement;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.message.MessageConnector;
import com.x.jpush.assemble.control.channel.DeviceStore;
import com.x.jpush.assemble.control.channel.TemplateException;
import org.apache.commons.lang3.StringUtils;

/** 删除 FCM 设备. */
class ActionUnbindFcm extends StandardJaxrsAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		if (StringUtils.isBlank(wi.getToken())) {
			throw new TemplateException("token 不能为空");
		}
		DeviceStore.unbind(MessageConnector.CONSUME_FCM, effectivePerson.getDistinguishedName(), wi.getToken());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = -1884021596337150274L;

		@FieldDescribe("Firebase SDK 返回的设备 token")
		private String token;

		public String getToken() {
			return StringUtils.trimToEmpty(token);
		}

		public void setToken(String token) {
			this.token = token;
		}
	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 2946110358827704416L;

	}

}

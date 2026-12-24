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

/** 登记 FCM 设备, 每人只保留最后登记的一个, token 变化后要重新登记. */
class ActionBindFcm extends StandardJaxrsAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		if (StringUtils.isBlank(wi.getToken()) || wi.getToken().length() > DeviceStore.MAX_DEVICE_ID) {
			throw new TemplateException("token 不能为空, 且不能超过 " + DeviceStore.MAX_DEVICE_ID + " 个字符");
		}
		if (!StringUtils.equalsAny(wi.getDeviceType(), "android", "ios", "web")) {
			throw new TemplateException("deviceType 只能是 android, ios 或 web");
		}
		DeviceStore.bind(MessageConnector.CONSUME_FCM, effectivePerson.getDistinguishedName(), wi.getToken(),
				wi.getDeviceType(), true);
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = 7410288364502291735L;

		@FieldDescribe("Firebase SDK 返回的设备 token")
		private String token;
		@FieldDescribe("设备类型: android, ios, web")
		private String deviceType;

		public String getToken() {
			return StringUtils.trimToEmpty(token);
		}

		public void setToken(String token) {
			this.token = token;
		}

		public String getDeviceType() {
			return deviceType;
		}

		public void setDeviceType(String deviceType) {
			this.deviceType = deviceType;
		}
	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = -3157729004418265093L;

	}

}

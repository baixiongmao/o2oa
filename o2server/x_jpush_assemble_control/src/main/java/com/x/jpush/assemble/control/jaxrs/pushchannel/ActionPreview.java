package com.x.jpush.assemble.control.jaxrs.pushchannel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PushChannels;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.jpush.assemble.control.channel.ChannelCheck;
import com.x.jpush.assemble.control.channel.PushSender;
import com.x.jpush.assemble.control.channel.TemplateEngine;
import com.x.jpush.assemble.control.channel.TemplateException;

class ActionPreview extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		TemplateWi wi = this.convertToWrapIn(jsonElement, TemplateWi.class);
		checkChannel(wi.getChannel());
		PushChannels config = PushChannels.current();
		Wo wo = new Wo();
		wo.setVariables(wi.variables(config.getWebUrl()));
		try {
			wo.setMatch(TemplateEngine.test(wi.getCondition(), wo.getVariables()));
			wo.setPayload(PushSender.payload(config, wi.getChannel(), wi.getTemplate(), wi));
			wo.setWarning(ChannelCheck.warning(wi.getChannel(), wo.getPayload()));
		} catch (TemplateException e) {
			// 模板写到一半时出错很正常, 作为预览结果返回, 不弹出错误
			wo.setError(e.getMessage());
		}
		ActionResult<Wo> result = new ActionResult<>();
		result.setData(wo);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 5207713846680513094L;

		@FieldDescribe("发送给接口的内容")
		private JsonObject payload;
		@FieldDescribe("可以使用的变量")
		private JsonObject variables;
		@FieldDescribe("是否满足发送条件")
		private Boolean match;
		@FieldDescribe("模板错误")
		private String error;
		@FieldDescribe("提示")
		private String warning;

		public JsonObject getPayload() {
			return payload;
		}

		public void setPayload(JsonObject payload) {
			this.payload = payload;
		}

		public JsonObject getVariables() {
			return variables;
		}

		public void setVariables(JsonObject variables) {
			this.variables = variables;
		}

		public Boolean getMatch() {
			return match;
		}

		public void setMatch(Boolean match) {
			this.match = match;
		}

		public String getError() {
			return error;
		}

		public void setError(String error) {
			this.error = error;
		}

		public String getWarning() {
			return warning;
		}

		public void setWarning(String warning) {
			this.warning = warning;
		}
	}

}

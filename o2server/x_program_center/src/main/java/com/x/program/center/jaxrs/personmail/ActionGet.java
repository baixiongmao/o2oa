package com.x.program.center.jaxrs.personmail;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;

class ActionGet extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson) throws Exception {
		checkManager(effectivePerson);
		PersonMail config = PersonMail.current();
		Wo wo = new Wo();
		wo.setResetEnable(config.getResetEnable());
		wo.setHost(config.getHost());
		wo.setPort(config.getPort());
		wo.setSecurity(config.getSecurity());
		wo.setUsername(config.getUsername());
		wo.setFrom(config.getFrom());
		wo.setFromName(config.getFromName());
		wo.setBindMode(config.getBindMode());
		wo.setPasswordExists(StringUtils.isNotEmpty(config.getPassword()));
		ActionResult<Wo> result = new ActionResult<>();
		result.setData(wo);
		return result;
	}

	public static class Wo extends PersonMail {

		private static final long serialVersionUID = 7265140938817204456L;

		@FieldDescribe("是否已经保存了密码")
		private Boolean passwordExists;

		public Boolean getPasswordExists() {
			return passwordExists;
		}

		public void setPasswordExists(Boolean passwordExists) {
			this.passwordExists = passwordExists;
		}

	}

}

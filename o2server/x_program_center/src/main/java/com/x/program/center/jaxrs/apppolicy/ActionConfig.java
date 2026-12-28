package com.x.program.center.jaxrs.apppolicy;

import com.x.base.core.project.config.AppPolicy;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;

/** 全部内容, 用于后台编辑. */
class ActionConfig extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson) throws Exception {
		checkManager(effectivePerson);
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setDocuments(AppPolicy.current().getDocuments());
		result.setData(wo);
		return result;
	}

	public static class Wo extends AppPolicy {

		private static final long serialVersionUID = 5820193746610293857L;

	}

}

package com.x.program.center.jaxrs.apppolicy;

import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;

abstract class BaseAction extends StandardJaxrsAction {

	protected void checkManager(EffectivePerson effectivePerson) throws Exception {
		if (!effectivePerson.isManager()) {
			throw new ExceptionAccessDenied(effectivePerson);
		}
	}

}

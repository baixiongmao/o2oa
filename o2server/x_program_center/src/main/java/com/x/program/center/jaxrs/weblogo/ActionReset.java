package com.x.program.center.jaxrs.weblogo;

import java.util.List;

import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;

class ActionReset extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionReset.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, String name) throws Exception {
		ActionResult<Wo> result = new ActionResult<>();
		checkManager(effectivePerson);
		List<LogoType> types = LogoType.parse(name);
		synchronized (LOCK) {
			LogoStore store = new LogoStore();
			for (LogoType type : types) {
				store.reset(type);
			}
		}
		flushIfNecessary(effectivePerson, types);
		LOGGER.info("{}恢复默认页面logo: {}.", effectivePerson.getDistinguishedName(), name);
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = -2873321040914560211L;

	}

}

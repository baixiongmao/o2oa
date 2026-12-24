package com.x.program.center.jaxrs.apprelease;

import java.util.ArrayList;
import java.util.List;

import com.x.base.core.project.bean.WrapCopier;
import com.x.base.core.project.bean.WrapCopierFactory;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;

/** 发布记录, 包括已经下架的. */
class ActionList extends BaseAction {

	ActionResult<List<Wo>> execute(EffectivePerson effectivePerson) throws Exception {
		checkManager(effectivePerson);
		ActionResult<List<Wo>> result = new ActionResult<>();
		List<Wo> wos = new ArrayList<>();
		for (AppRelease o : new AppReleaseStore().list()) {
			wos.add(Wo.copier.copy(o));
		}
		result.setData(wos);
		return result;
	}

	public static class Wo extends AppRelease {

		private static final long serialVersionUID = 3365719240816027754L;

		static WrapCopier<AppRelease, Wo> copier = WrapCopierFactory.wo(AppRelease.class, Wo.class, null, null);

	}

}

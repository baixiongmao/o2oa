package com.x.program.center.jaxrs.apprelease;

import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WoId;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;

/** 删除发布记录和上传的安装包, 不能恢复. */
class ActionDelete extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionDelete.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, String id) throws Exception {
		checkManager(effectivePerson);
		AppRelease release = new AppReleaseStore().delete(id);
		LOGGER.info("{} 删除了 App 发布记录: {} {}({}), {}.", effectivePerson.getDistinguishedName(), release.getPlatform(),
				release.getVersion(), release.getBuild(), release.getDownloadUrl());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setId(id);
		result.setData(wo);
		return result;
	}

	public static class Wo extends WoId {

		private static final long serialVersionUID = 6471928305518264907L;

	}

}

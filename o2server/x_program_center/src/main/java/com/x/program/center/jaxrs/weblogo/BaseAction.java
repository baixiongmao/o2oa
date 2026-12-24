package com.x.program.center.jaxrs.weblogo;

import java.util.List;
import java.util.Map;

import com.x.base.core.project.config.CenterServer;
import com.x.base.core.project.config.Config;
import com.x.base.core.project.connection.CipherConnectionAction;
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.program.center.ThisApplication;

abstract class BaseAction extends StandardJaxrsAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(BaseAction.class);

	/** 同一时间只允许一个修改操作. */
	protected static final Object LOCK = new Object();

	protected void checkManager(EffectivePerson effectivePerson) throws Exception {
		if (!effectivePerson.isManager()) {
			throw new ExceptionAccessDenied(effectivePerson);
		}
	}

	/** 二维码 logo 缓存在 Config 中, 修改后需要通知各应用重新读取. */
	protected void flushIfNecessary(EffectivePerson effectivePerson, List<LogoType> types) throws Exception {
		if (!types.contains(LogoType.QRCODE)) {
			return;
		}
		Config.flush();
		ThisApplication.context().applications().values().forEach(list -> list.forEach(app -> {
			try {
				CipherConnectionAction.get(effectivePerson.getDebugger(), app, "cache", "config", "flush");
			} catch (Exception e) {
				LOGGER.error(e);
			}
		}));
		for (Map.Entry<String, CenterServer> entry : Config.nodes().centerServers().orderedEntry()) {
			try {
				CipherConnectionAction.get(effectivePerson.getDebugger(),
						Config.url_x_program_center_jaxrs(entry, "cache", "config", "flush"));
			} catch (Exception e) {
				LOGGER.error(e);
			}
		}
	}

}

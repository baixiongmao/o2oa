package com.x.program.center.jaxrs.personmail;

import org.apache.commons.lang3.BooleanUtils;

import com.google.gson.JsonElement;
import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.mail.MailSender;

class ActionSave extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionSave.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		PersonMail config = wi.config();
		fillPassword(config);
		boolean bind = !PersonMail.BIND_OFF.equals(config.getBindMode());
		if (bind || BooleanUtils.isTrue(config.getResetEnable())) {
			// 邮件发不出去时启用强制绑定, 没有邮箱的人都不能登录, 所以先确认邮箱可以使用
			checkConfigured(config);
			try {
				MailSender.check(config);
			} catch (Exception e) {
				throw new ExceptionPersonMail("没有保存, 发件邮箱连接失败: " + reason(e));
			}
		}
		PersonMail.save(config);
		LOGGER.info("{} 修改了邮箱配置, 绑定邮箱: {}, 邮件重置密码: {}.", effectivePerson.getDistinguishedName(), config.getBindMode(),
				config.getResetEnable());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wi extends PersonMailWi {

		private static final long serialVersionUID = 2093847561120394857L;

	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 8120394756610293847L;

	}

}

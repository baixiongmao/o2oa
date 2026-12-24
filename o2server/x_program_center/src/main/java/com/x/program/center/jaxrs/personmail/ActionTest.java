package com.x.program.center.jaxrs.personmail;

import com.google.gson.JsonElement;
import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.mail.MailMessage;
import com.x.base.core.project.mail.MailSender;
import com.x.base.core.project.tools.StringTools;

/** 只有管理员可以使用, 发送失败时返回具体原因. */
class ActionTest extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		PersonMail config = wi.config();
		fillPassword(config);
		checkConfigured(config);
		if (!StringTools.isMail(wi.getTo())) {
			throw new ExceptionPersonMail("请输入正确格式的收件人邮箱.");
		}
		try {
			MailSender.send(config, new MailMessage(wi.getTo(), "O2OA 测试邮件 / Test email",
					"<p>收到这封邮件，说明发件邮箱配置正确。</p><p>If you received this email, the mail settings are correct.</p>"));
		} catch (Exception e) {
			throw new ExceptionPersonMail("发送失败: " + reason(e));
		}
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wi extends PersonMailWi {

		private static final long serialVersionUID = 5647382910564738291L;

	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 3948571602394857160L;

	}

}

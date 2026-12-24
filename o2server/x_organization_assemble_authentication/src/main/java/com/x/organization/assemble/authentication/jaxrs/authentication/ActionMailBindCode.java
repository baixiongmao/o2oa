package com.x.organization.assemble.authentication.jaxrs.authentication;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.mail.MailCode;
import com.x.base.core.project.mail.MailMessage;
import com.x.organization.assemble.authentication.ThisApplication;
import com.x.organization.core.entity.Person;

/** 发送绑定邮箱的验证码. 邮箱已被使用、发送太频繁时返回结果都一样, 原因只写在日志中. */
class ActionMailBindCode extends BaseMailBindAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionMailBindCode.class);

	ActionResult<Wo> execute(JsonElement jsonElement) throws Exception {
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			Person person = person(emc, wi.getTicket());
			String mail = mail(wi.getMail());
			if (used(emc, mail)) {
				LOGGER.info("没有发送绑定邮箱邮件, 邮箱已被使用: {}, 用户: {}.", mail, person.getDistinguishedName());
			} else {
				String code = MailCode.create(mailKey(person), mail);
				if (code.isEmpty()) {
					LOGGER.info("没有发送绑定邮箱邮件, 发送太频繁: {}.", person.getDistinguishedName());
				} else {
					ThisApplication.mailQueue.send(MailMessage.bind(mail, person.getName(), code,
							StringUtils.defaultIfBlank(person.getLanguage(), wi.getLanguage())));
				}
			}
		}
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wi extends MailWi {

		private static final long serialVersionUID = 1960437285511840937L;

	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 3817465029917356620L;

	}

}

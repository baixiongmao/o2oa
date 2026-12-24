package com.x.organization.assemble.personal.jaxrs.reset;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.Config;
import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.mail.MailCode;
import com.x.base.core.project.mail.MailPromptException;
import com.x.organization.assemble.personal.Business;
import com.x.organization.core.entity.Person;

/** 使用邮件验证码重置密码. */
class ActionMailReset extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionMailReset.class);

	ActionResult<Wo> execute(JsonElement jsonElement) throws Exception {
		if (!PersonMail.current().resetEnabled()) {
			throw MailPromptException.disabled();
		}
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		if (StringUtils.isAnyBlank(wi.getCredential(), wi.getPassword(), wi.getCodeAnswer())) {
			throw MailPromptException.empty();
		}
		String password = decrypt(wi.getPassword());
		// 先检查新密码, 不符合规则时验证码还可以继续使用
		if (!password.matches(Config.person().getPasswordRegex())) {
			throw new ExceptionInvalidPassword(Config.person().getPasswordRegexHint());
		}
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			Business business = new Business(emc);
			Person person = findPerson(business, StringUtils.trim(decrypt(wi.getCredential())));
			if (!resettable(person) || StringUtils.isBlank(person.getMail())
					|| !MailCode.validate(mailKey(person), person.getMail(), wi.getCodeAnswer())) {
				throw MailPromptException.invalidCode();
			}
			resetPassword(business, person, password);
			LOGGER.info("{} 通过邮件重置了密码.", person.getDistinguishedName());
		}
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setValue(true);
		result.setData(wo);
		return result;
	}

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = 2219057346083341905L;

		@FieldDescribe("用户标识")
		private String credential;
		@FieldDescribe("新密码")
		private String password;
		@FieldDescribe("邮件验证码")
		private String codeAnswer;

		public String getCredential() {
			return credential;
		}

		public void setCredential(String credential) {
			this.credential = credential;
		}

		public String getPassword() {
			return password;
		}

		public void setPassword(String password) {
			this.password = password;
		}

		public String getCodeAnswer() {
			return codeAnswer;
		}

		public void setCodeAnswer(String codeAnswer) {
			this.codeAnswer = codeAnswer;
		}

	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 7340195522860716438L;

	}

}

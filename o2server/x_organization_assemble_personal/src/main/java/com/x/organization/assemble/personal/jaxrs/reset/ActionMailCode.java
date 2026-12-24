package com.x.organization.assemble.personal.jaxrs.reset;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.mail.MailCode;
import com.x.base.core.project.mail.MailMessage;
import com.x.base.core.project.mail.MailPromptException;
import com.x.organization.assemble.personal.Business;
import com.x.organization.assemble.personal.ThisApplication;
import com.x.organization.core.entity.Person;

/** 发送重置密码的验证码. 用户不存在、没有邮箱、被禁用、发送太频繁时返回结果都一样, 原因只写在日志中. */
class ActionMailCode extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionMailCode.class);

	ActionResult<Wo> execute(JsonElement jsonElement) throws Exception {
		if (!PersonMail.current().resetEnabled()) {
			throw MailPromptException.disabled();
		}
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		if (StringUtils.isBlank(wi.getCredential())) {
			throw new ExceptionCredentialEmpty();
		}
		String credential = StringUtils.trim(decrypt(wi.getCredential()));
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			Person person = findPerson(new Business(emc), credential);
			if (!resettable(person) || StringUtils.isBlank(person.getMail())) {
				LOGGER.info("没有发送重置密码邮件, 用户不存在、已禁用或没有绑定邮箱: {}.", credential);
			} else {
				String code = MailCode.create(mailKey(person), person.getMail());
				if (code.isEmpty()) {
					LOGGER.info("没有发送重置密码邮件, 发送太频繁: {}.", person.getDistinguishedName());
				} else {
					ThisApplication.mailQueue.send(MailMessage.reset(person.getMail(), person.getName(), code,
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

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = 4085203516697304412L;

		@FieldDescribe("用户标识")
		private String credential;
		@FieldDescribe("页面当前的语言,用户没有设置语言时使用")
		private String language;

		public String getCredential() {
			return credential;
		}

		public void setCredential(String credential) {
			this.credential = credential;
		}

		public String getLanguage() {
			return language;
		}

		public void setLanguage(String language) {
			this.language = language;
		}

	}

	public static class Wo extends WrapBoolean {

		private static final long serialVersionUID = 6924710358210447713L;

	}

}

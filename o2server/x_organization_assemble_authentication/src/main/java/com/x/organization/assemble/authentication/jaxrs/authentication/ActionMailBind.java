package com.x.organization.assemble.authentication.jaxrs.authentication;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonElement;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.project.cache.CacheManager;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.mail.MailCode;
import com.x.base.core.project.mail.MailPromptException;
import com.x.organization.assemble.authentication.Business;
import com.x.organization.core.entity.Person;

/** 绑定邮箱, 成功后直接登录. */
class ActionMailBind extends BaseMailBindAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionMailBind.class);

	ActionResult<Wo> execute(HttpServletRequest request, HttpServletResponse response, JsonElement jsonElement)
			throws Exception {
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
			Person person = person(emc, wi.getTicket());
			String mail = mail(wi.getMail());
			// 发送以后邮箱可能已经被别人绑定
			if (!MailCode.validate(mailKey(person), mail, wi.getCodeAnswer()) || used(emc, mail)) {
				throw MailPromptException.invalidCode();
			}
			emc.beginTransaction(Person.class);
			person.setMail(mail);
			emc.commit();
			CacheManager.notify(Person.class);
			MailBindTicket.remove(wi.getTicket());
			LOGGER.info("{} 绑定了邮箱: {}.", person.getDistinguishedName(), mail);
			ActionResult<Wo> result = new ActionResult<>();
			result.setData(this.user(request, response, new Business(emc), person, Wo.class, MailBind.SKIP));
			return result;
		}
	}

	public static class Wi extends MailWi {

		private static final long serialVersionUID = 8841930275506317749L;

	}

	public static class Wo extends AbstractWoAuthentication {

		private static final long serialVersionUID = 6203947715580924413L;

	}

}

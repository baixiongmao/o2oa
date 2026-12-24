package com.x.organization.assemble.authentication.jaxrs.authentication;

import java.util.Locale;

import javax.persistence.EntityManager;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.entity.JpaObject;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.mail.MailPromptException;
import com.x.base.core.project.tools.StringTools;
import com.x.organization.core.entity.Person;
import com.x.organization.core.entity.Person_;

/** 登录时绑定邮箱. */
abstract class BaseMailBindAction extends BaseAction {

	/** 凭证对应的用户, 已经有邮箱时不能再用凭证修改. */
	protected Person person(EntityManagerContainer emc, String ticket) throws Exception {
		String id = MailBindTicket.person(ticket);
		Person person = id == null ? null : emc.find(id, Person.class);
		if (person == null || StringUtils.isNotBlank(person.getMail())) {
			throw MailPromptException.ticketExpired();
		}
		return person;
	}

	protected String mail(String text) throws Exception {
		String mail = StringUtils.trimToEmpty(text);
		if (mail.isEmpty() || mail.length() > JpaObject.length_64B || !StringTools.isMail(mail)) {
			throw MailPromptException.invalidMail();
		}
		return mail;
	}

	protected boolean used(EntityManagerContainer emc, String mail) throws Exception {
		EntityManager em = emc.get(Person.class);
		CriteriaBuilder cb = em.getCriteriaBuilder();
		CriteriaQuery<Long> cq = cb.createQuery(Long.class);
		Root<Person> root = cq.from(Person.class);
		cq.select(cb.count(root)).where(cb.equal(cb.lower(root.get(Person_.mail)), mail.toLowerCase(Locale.ROOT)));
		return em.createQuery(cq).getSingleResult() > 0;
	}

	protected static String mailKey(Person person) {
		return "bind:" + person.getId();
	}

	public static class MailWi extends GsonPropertyObject {

		private static final long serialVersionUID = 5502846113790628844L;

		@FieldDescribe("登录时返回的凭证")
		private String ticket;
		@FieldDescribe("邮箱地址")
		private String mail;
		@FieldDescribe("邮件验证码")
		private String codeAnswer;
		@FieldDescribe("页面当前的语言,用户没有设置语言时使用")
		private String language;

		public String getTicket() {
			return ticket;
		}

		public void setTicket(String ticket) {
			this.ticket = ticket;
		}

		public String getMail() {
			return mail;
		}

		public void setMail(String mail) {
			this.mail = mail;
		}

		public String getCodeAnswer() {
			return codeAnswer;
		}

		public void setCodeAnswer(String codeAnswer) {
			this.codeAnswer = codeAnswer;
		}

		public String getLanguage() {
			return language;
		}

		public void setLanguage(String language) {
			this.language = language;
		}

	}

}

package com.x.program.center.jaxrs.personmail;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;

abstract class BaseAction extends StandardJaxrsAction {

	protected void checkManager(EffectivePerson effectivePerson) throws Exception {
		if (!effectivePerson.isManager()) {
			throw new ExceptionAccessDenied(effectivePerson);
		}
	}

	/** 密码不返回给页面, 页面没有填写时沿用原来的. 服务器或用户名变化时必须重新填写, 避免把密码发给别的服务器. */
	protected void fillPassword(PersonMail config) throws Exception {
		PersonMail old = PersonMail.current();
		if (StringUtils.isEmpty(config.getPassword()) && StringUtils.isNotEmpty(old.getPassword())
				&& StringUtils.isNotBlank(config.getUsername())) {
			if (!StringUtils.equalsIgnoreCase(config.getHost(), old.getHost())
					|| !StringUtils.equals(config.getUsername(), old.getUsername())) {
				throw new ExceptionPersonMail("修改了服务器或用户名, 请重新填写密码.");
			}
			config.setPassword(old.getPassword());
		}
	}

	protected void checkConfigured(PersonMail config) throws Exception {
		if (!config.configured()) {
			throw new ExceptionPersonMail("请先填写 SMTP 服务器和发件人地址.");
		}
	}

	protected static String reason(Exception e) {
		return StringUtils.normalizeSpace(StringUtils.defaultIfBlank(e.getMessage(), e.getClass().getSimpleName()));
	}

	public static class PersonMailWi extends PersonMail {

		private static final long serialVersionUID = 1746390285502917364L;

		@FieldDescribe("测试邮件的收件人")
		private String to;

		public String getTo() {
			return StringUtils.trimToEmpty(to);
		}

		public void setTo(String to) {
			this.to = to;
		}

		PersonMail config() {
			PersonMail o = new PersonMail();
			o.setResetEnable(this.getResetEnable());
			o.setHost(this.getHost());
			o.setPort(this.getPort());
			o.setSecurity(this.getSecurity());
			o.setUsername(this.getUsername());
			o.setPassword(this.getPassword());
			o.setFrom(this.getFrom());
			o.setFromName(this.getFromName());
			o.setBindMode(this.getBindMode());
			return o;
		}

	}

}

package com.x.base.core.project.mail;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.exception.LanguagePromptException;

/** 登录页面上和邮箱有关的提示, 按浏览器语言返回. */
public class MailPromptException extends LanguagePromptException {

	private static final long serialVersionUID = 5170346218895027614L;

	private final String en;
	private final String es;

	private MailPromptException(String zh, String en, String es) {
		super(zh);
		this.en = en;
		this.es = es;
	}

	public static MailPromptException invalidCode() {
		return new MailPromptException("验证码错误或已失效.", "The code is incorrect or has expired.",
				"El código es incorrecto o ha caducado.");
	}

	public static MailPromptException invalidMail() {
		return new MailPromptException("请输入正确格式的邮箱地址.", "Please enter a valid email address.",
				"Introduzca un correo electrónico válido.");
	}

	public static MailPromptException empty() {
		return new MailPromptException("请把内容填写完整.", "Please fill in all fields.", "Complete todos los campos.");
	}

	public static MailPromptException ticketExpired() {
		return new MailPromptException("操作已超时, 请重新登录.", "Your session timed out. Please log in again.",
				"La sesión ha caducado. Inicie sesión de nuevo.");
	}

	public static MailPromptException bindRequired() {
		return new MailPromptException("您还没有绑定邮箱, 请先在网页端用密码登录并绑定邮箱.",
				"Please log in with your password on the web page and link an email address first.",
				"Primero inicie sesión con su contraseña en la página web y vincule un correo electrónico.");
	}

	public static MailPromptException disabled() {
		return new MailPromptException("系统没有启用这个功能.", "This feature is not enabled.", "Esta función no está habilitada.");
	}

	@Override
	public String getFormatMessage(String key, String language) {
		if (StringUtils.startsWithIgnoreCase(language, "en")) {
			return en;
		}
		return StringUtils.startsWithIgnoreCase(language, "es") ? es : getMessage();
	}

}

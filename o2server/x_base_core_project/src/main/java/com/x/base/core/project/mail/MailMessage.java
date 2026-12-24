package com.x.base.core.project.mail;

import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

import com.x.base.core.project.config.Config;

/** 等待发送的一封邮件. */
public class MailMessage {

	public final String to;
	public final String subject;
	public final String html;

	public MailMessage(String to, String subject, String html) {
		this.to = to;
		this.subject = subject;
		this.html = html;
	}

	/** 重置密码的验证码邮件. */
	public static MailMessage reset(String to, String name, String code, String language) throws Exception {
		return code(to, name, code, language,
				new String[] { "重置密码验证码", "您正在重置登录密码，验证码是：", "如果不是您本人操作，请忽略这封邮件，您的密码不会改变。" },
				new String[] { "Password reset code", "Use this code to reset your password:",
						"If you did not request this, ignore this email. Your password will not change." },
				new String[] { "Código para restablecer la contraseña", "Use este código para restablecer su contraseña:",
						"Si no lo solicitó, ignore este correo. Su contraseña no cambiará." });
	}

	/** 绑定邮箱的验证码邮件. */
	public static MailMessage bind(String to, String name, String code, String language) throws Exception {
		return code(to, name, code, language,
				new String[] { "绑定邮箱验证码", "您正在绑定这个邮箱，验证码是：", "如果不是您本人操作，请忽略这封邮件。" },
				new String[] { "Email verification code", "Use this code to link this email address:",
						"If you did not request this, ignore this email." },
				new String[] { "Código de verificación de correo", "Use este código para vincular este correo:",
						"Si no lo solicitó, ignore este correo." });
	}

	private static MailMessage code(String to, String name, String code, String language, String[] zh, String[] en,
			String[] es) throws Exception {
		String lang = StringUtils.defaultIfBlank(language, Config.person().getLanguage());
		lang = StringUtils.defaultIfBlank(lang, "zh").toLowerCase(Locale.ROOT);
		String[] text = zh;
		String hello = "您好，";
		String expire = "验证码 " + MailCode.EXPIRE_MINUTES + " 分钟内有效，请不要告诉他人。";
		if (lang.startsWith("en")) {
			text = en;
			hello = "Hello ";
			expire = "The code is valid for " + MailCode.EXPIRE_MINUTES + " minutes. Do not share it with anyone.";
		} else if (lang.startsWith("es")) {
			text = es;
			hello = "Hola ";
			expire = "El código es válido durante " + MailCode.EXPIRE_MINUTES + " minutos. No lo comparta con nadie.";
		}
		String html = "<div style=\"font-size:15px;line-height:1.8;color:#333\"><p>" + hello
				+ StringEscapeUtils.escapeHtml4(StringUtils.defaultString(name)) + "</p><p>" + text[1]
				+ "</p><p style=\"font-size:28px;font-weight:bold;letter-spacing:4px\">" + code + "</p><p>" + expire
				+ "</p><p style=\"color:#888\">" + text[2] + "</p></div>";
		return new MailMessage(to, "[" + Config.collect().getTitle() + "] " + text[0], html);
	}

}

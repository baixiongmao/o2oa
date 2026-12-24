package com.x.base.core.project.mail;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;

import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.config.Config;
import com.x.base.core.project.config.PersonMail;

/** 通过 smtp 发送邮件. */
public class MailSender {

	private static final String TIMEOUT = "15000";

	private MailSender() {
		// nothing
	}

	public static void send(PersonMail config, MailMessage mail) throws Exception {
		Session session = session(config);
		MimeMessage mime = new MimeMessage(session);
		String utf8 = StandardCharsets.UTF_8.name();
		mime.setFrom(new InternetAddress(config.getFrom(),
				StringUtils.defaultIfBlank(config.getFromName(), Config.collect().getTitle()), utf8));
		mime.setRecipient(Message.RecipientType.TO, new InternetAddress(mail.to, true));
		mime.setSubject(mail.subject, utf8);
		mime.setText(mail.html, utf8, "html");
		mime.setSentDate(new Date());
		mime.saveChanges();
		try (Transport transport = session.getTransport("smtp")) {
			connect(transport, config);
			transport.sendMessage(mime, mime.getAllRecipients());
		}
	}

	/** 只连接并登录, 不发送邮件. */
	public static void check(PersonMail config) throws MessagingException {
		try (Transport transport = session(config).getTransport("smtp")) {
			connect(transport, config);
		}
	}

	private static void connect(Transport transport, PersonMail config) throws MessagingException {
		if (StringUtils.isBlank(config.getUsername())) {
			transport.connect();
		} else {
			transport.connect(config.getHost(), config.getPort(), config.getUsername(), config.getPassword());
		}
	}

	private static Session session(PersonMail config) {
		boolean ssl = PersonMail.SECURITY_SSL.equals(config.getSecurity());
		boolean starttls = PersonMail.SECURITY_STARTTLS.equals(config.getSecurity());
		Properties p = new Properties();
		p.setProperty("mail.smtp.host", config.getHost());
		p.setProperty("mail.smtp.port", config.getPort().toString());
		p.setProperty("mail.smtp.auth", Boolean.toString(StringUtils.isNotBlank(config.getUsername())));
		p.setProperty("mail.smtp.ssl.enable", Boolean.toString(ssl));
		p.setProperty("mail.smtp.starttls.enable", Boolean.toString(starttls));
		// 服务器不支持加密时直接失败, 不用明文发送密码
		p.setProperty("mail.smtp.starttls.required", Boolean.toString(starttls));
		p.setProperty("mail.smtp.ssl.checkserveridentity", "true");
		p.setProperty("mail.smtp.connectiontimeout", TIMEOUT);
		p.setProperty("mail.smtp.timeout", TIMEOUT);
		p.setProperty("mail.smtp.writetimeout", TIMEOUT);
		return Session.getInstance(p);
	}

}

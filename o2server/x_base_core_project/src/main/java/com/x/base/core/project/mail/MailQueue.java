package com.x.base.core.project.mail;

import com.x.base.core.project.config.PersonMail;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.queue.AbstractQueue;

/** 在后台发送邮件. 发送失败只写日志, 不告诉前端, 前端也不能通过响应时间判断有没有发送. */
public class MailQueue extends AbstractQueue<MailMessage> {

	private static final Logger LOGGER = LoggerFactory.getLogger(MailQueue.class);

	@Override
	protected void execute(MailMessage mail) throws Exception {
		try {
			MailSender.send(PersonMail.current(), mail);
			LOGGER.info("验证码邮件已发送: {}.", mail.to);
		} catch (Exception e) {
			LOGGER.warn("验证码邮件发送失败, 收件人: {}, 原因: {}", mail.to, e.getMessage());
		}
	}

}

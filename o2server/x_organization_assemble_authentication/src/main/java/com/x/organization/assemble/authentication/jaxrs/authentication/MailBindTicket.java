package com.x.organization.assemble.authentication.jaxrs.authentication;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.lang3.StringUtils;

/** 密码验证通过后发给前端, 用来绑定邮箱. 保存在内存中, 重启后要重新登录. */
class MailBindTicket {

	private static final long EXPIRE = 20 * 60 * 1000L;
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Map<String, MailBindTicket> TICKETS = new ConcurrentHashMap<>();

	private final String person;
	private final long expire;

	private MailBindTicket(String person) {
		this.person = person;
		this.expire = System.currentTimeMillis() + EXPIRE;
	}

	static String create(String person) {
		long now = System.currentTimeMillis();
		TICKETS.values().removeIf(o -> o.expire < now);
		byte[] bytes = new byte[24];
		RANDOM.nextBytes(bytes);
		String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		TICKETS.put(ticket, new MailBindTicket(person));
		return ticket;
	}

	/** 返回用户 id, 失效时返回空. */
	static String person(String ticket) {
		MailBindTicket o = TICKETS.get(StringUtils.defaultString(ticket));
		return o == null || o.expire < System.currentTimeMillis() ? null : o.person;
	}

	static void remove(String ticket) {
		TICKETS.remove(ticket);
	}

}

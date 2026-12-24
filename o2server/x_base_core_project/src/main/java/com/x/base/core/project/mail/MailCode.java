package com.x.base.core.project.mail;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

/**
 * 邮件验证码, 保存在内存中, 重启后失效.
 * <p>
 * 每个 key 只有最后一次的验证码有效, 只能使用一次, 输错 5 次作废; 每分钟最多发送一次, 每小时最多 5 次.
 */
public class MailCode {

	public static final int EXPIRE_MINUTES = 10;

	private static final int MAX_FAILURE = 5;
	private static final int MAX_SEND = 5;
	private static final long SEND_INTERVAL = 55 * 1000L;
	private static final long SEND_WINDOW = 60 * 60 * 1000L;

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Map<String, Entry> ENTRIES = new HashMap<>();

	private static class Entry {
		private String target;
		private String code = "";
		private long expire;
		private int failure;
		private final Deque<Long> sends = new ArrayDeque<>();
	}

	private MailCode() {
		// nothing
	}

	/** 生成验证码, 发送太频繁时返回空. */
	public static String create(String key, String target) {
		return create(key, target, System.currentTimeMillis());
	}

	static synchronized String create(String key, String target, long now) {
		ENTRIES.values().removeIf(o -> o.expire < now && o.sends.peekLast() < now - SEND_WINDOW);
		Entry o = ENTRIES.computeIfAbsent(key, k -> new Entry());
		while (!o.sends.isEmpty() && o.sends.peekFirst() < now - SEND_WINDOW) {
			o.sends.removeFirst();
		}
		if (o.sends.size() >= MAX_SEND || (!o.sends.isEmpty() && now - o.sends.peekLast() < SEND_INTERVAL)) {
			return "";
		}
		o.sends.addLast(now);
		o.target = target;
		o.code = String.format("%06d", RANDOM.nextInt(1000000));
		o.expire = now + EXPIRE_MINUTES * 60 * 1000L;
		o.failure = 0;
		return o.code;
	}

	/** 验证码正确时立即作废. target 要和发送时一致. */
	public static boolean validate(String key, String target, String code) {
		return validate(key, target, code, System.currentTimeMillis());
	}

	static synchronized boolean validate(String key, String target, String code, long now) {
		Entry o = ENTRIES.get(key);
		if (o == null || o.code.isEmpty() || o.expire < now) {
			return false;
		}
		boolean match = MessageDigest.isEqual(o.code.getBytes(StandardCharsets.UTF_8),
				StringUtils.trimToEmpty(code).getBytes(StandardCharsets.UTF_8))
				&& StringUtils.equalsIgnoreCase(o.target, target);
		if (match || ++o.failure >= MAX_FAILURE) {
			o.code = "";
		}
		return match;
	}

}

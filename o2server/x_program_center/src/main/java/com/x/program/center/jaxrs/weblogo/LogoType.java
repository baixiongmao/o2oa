package com.x.program.center.jaxrs.weblogo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 页面上可以更换的 logo 位置.
 */
enum LogoType {

	/** 登录页系统名称左侧的 logo, 36x36 */
	LOGIN("login", "image/png"),
	/** 桌面左上角开始菜单按钮, 40x40, 每个皮肤一份 */
	DESKTOP("desktop", "image/png"),
	/** 桌面背景水印, 500x300, 每个皮肤一份 */
	WATERMARK("watermark", "image/png"),
	/** 登录二维码中间的 logo, 64x64 */
	QRCODE("qrcode", "image/png"),
	/** 打开页面时的加载动画, 120x120 */
	LOADING("loading", "image/gif"),
	/** 浏览器标签页图标 */
	FAVICON("favicon", "image/x-icon");

	/** 一次设置全部位置 */
	static final String ALL = "all";

	private final String key;
	private final String mime;

	LogoType(String key, String mime) {
		this.key = key;
		this.mime = mime;
	}

	String key() {
		return key;
	}

	String mime() {
		return mime;
	}

	static List<LogoType> parse(String name) throws ExceptionLogoNotExist {
		if (ALL.equals(name)) {
			return new ArrayList<>(Arrays.asList(values()));
		}
		for (LogoType type : values()) {
			if (type.key.equals(name)) {
				return Collections.singletonList(type);
			}
		}
		throw new ExceptionLogoNotExist(name);
	}

}

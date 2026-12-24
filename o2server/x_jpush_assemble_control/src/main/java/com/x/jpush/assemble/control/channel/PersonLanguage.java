package com.x.jpush.assemble.control.channel;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.x_organization_assemble_control;
import com.x.base.core.project.config.Config;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.jpush.assemble.control.ThisApplication;

/** 接收人在个人设置中选择的语言, 在模板中用变量 lang 取得. */
public class PersonLanguage {

	private static final Logger LOGGER = LoggerFactory.getLogger(PersonLanguage.class);

	private static final String CHINESE = "zh-cn";

	private PersonLanguage() {
		// nothing
	}

	/** 取不到时返回空, 按系统默认语言发送, 不影响推送. */
	static String get(String person) {
		try {
			String flag = URLEncoder.encode(person, StandardCharsets.UTF_8);
			Wo wo = ThisApplication.context().applications()
					.getQuery(x_organization_assemble_control.class, "person/" + flag).getData(Wo.class);
			return wo == null ? "" : wo.getLanguage();
		} catch (Exception e) {
			LOGGER.warn("获取 {} 的语言失败, 使用系统默认语言: {}", person, e.getMessage());
			return "";
		}
	}

	/** 统一写法: zh, zh_CN 为 zh-cn, en-US 为 en, 没有设置时使用系统默认语言. */
	static String normalize(String language) {
		String text = language;
		if (StringUtils.isBlank(text)) {
			try {
				text = Config.person().getLanguage();
			} catch (Exception e) {
				LOGGER.warn("读取系统默认语言失败: {}", e.getMessage());
			}
		}
		text = StringUtils.trimToEmpty(text).replace('_', '-').toLowerCase(Locale.ROOT);
		if (text.isEmpty() || "zh".equals(text)) {
			return CHINESE;
		}
		return text.startsWith("zh-") ? text : StringUtils.substringBefore(text, "-");
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = -2087415936620417753L;

		private String language;

		public String getLanguage() {
			return language;
		}

		public void setLanguage(String language) {
			this.language = language;
		}
	}

}

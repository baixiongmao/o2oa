package com.x.program.center.jaxrs.apprelease;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.StandardJaxrsAction;

abstract class BaseAction extends StandardJaxrsAction {

	protected static final int MAX_NOTES = 5000;
	private static final int MAX_CUSTOM = 50;
	private static final int MAX_CUSTOM_VALUE = 5000;

	protected void checkManager(EffectivePerson effectivePerson) throws Exception {
		if (!effectivePerson.isManager()) {
			throw new ExceptionAccessDenied(effectivePerson);
		}
	}

	protected void checkNotes(String notes) throws ExceptionAppRelease {
		if (notes != null && notes.length() > MAX_NOTES) {
			throw new ExceptionAppRelease("更新内容不能超过 " + MAX_NOTES + " 个字.");
		}
	}

	/** 检查自定义字段, 保持填写的顺序. 为 null 时返回 null. */
	protected Map<String, String> custom(Map<String, String> map) throws ExceptionAppRelease {
		if (map == null) {
			return null;
		}
		if (map.size() > MAX_CUSTOM) {
			throw new ExceptionAppRelease("自定义字段不能超过 " + MAX_CUSTOM + " 个.");
		}
		Map<String, String> result = new LinkedHashMap<>();
		for (Map.Entry<String, String> entry : map.entrySet()) {
			String value = StringUtils.defaultString(entry.getValue());
			if (!entry.getKey().matches("[0-9A-Za-z_.-]{1,50}")) {
				throw new ExceptionAppRelease("自定义字段的名称只能使用字母、数字和 _ - . , 不能超过 50 个字.");
			}
			if (value.length() > MAX_CUSTOM_VALUE) {
				throw new ExceptionAppRelease("自定义字段 " + entry.getKey() + " 的内容不能超过 " + MAX_CUSTOM_VALUE + " 个字.");
			}
			result.put(entry.getKey(), value);
		}
		return result;
	}

}

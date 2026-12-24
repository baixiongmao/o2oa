package com.x.jpush.assemble.control.channel;

import com.x.base.core.project.exception.PromptException;

/** 模板写法错误, 重试没有意义. */
public class TemplateException extends PromptException {

	private static final long serialVersionUID = 2943610771520398177L;

	public TemplateException(String message) {
		super(message);
	}

}

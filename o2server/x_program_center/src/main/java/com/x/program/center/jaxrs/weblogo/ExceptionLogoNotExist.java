package com.x.program.center.jaxrs.weblogo;

import com.x.base.core.project.exception.LanguagePromptException;

class ExceptionLogoNotExist extends LanguagePromptException {

	private static final long serialVersionUID = -1530264498837465098L;

	ExceptionLogoNotExist(String name) {
		super("指定的 logo 位置不存在: {}", name);
	}

}

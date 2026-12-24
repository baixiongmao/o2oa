package com.x.program.center.jaxrs.weblogo;

import com.x.base.core.project.exception.LanguagePromptException;

class ExceptionIllegalLogo extends LanguagePromptException {

	private static final long serialVersionUID = 6202947116388225391L;

	ExceptionIllegalLogo(String reason) {
		super("logo 图片无效: {}", reason);
	}

}

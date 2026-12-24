package com.x.program.center.jaxrs.apprelease;

import com.x.base.core.project.exception.PromptException;

class ExceptionAppRelease extends PromptException {

	private static final long serialVersionUID = 7049218365520174638L;

	ExceptionAppRelease(String message) {
		super(message);
	}

}

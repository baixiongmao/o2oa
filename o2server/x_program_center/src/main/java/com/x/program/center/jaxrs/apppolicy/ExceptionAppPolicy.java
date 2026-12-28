package com.x.program.center.jaxrs.apppolicy;

import com.x.base.core.project.exception.PromptException;

class ExceptionAppPolicy extends PromptException {

	private static final long serialVersionUID = 1938475026617283940L;

	ExceptionAppPolicy(String message) {
		super(message);
	}

}

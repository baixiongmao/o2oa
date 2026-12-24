package com.x.program.center.jaxrs.personmail;

import com.x.base.core.project.exception.PromptException;

class ExceptionPersonMail extends PromptException {

	private static final long serialVersionUID = 4400183927561023874L;

	ExceptionPersonMail(String message) {
		super(message);
	}

}

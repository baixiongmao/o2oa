package com.x.program.center.jaxrs;

import javax.servlet.annotation.WebFilter;

import com.x.base.core.project.jaxrs.CipherManagerJaxrsFilter;

@WebFilter(urlPatterns = "/jaxrs/personmail/*", asyncSupported = true)
public class PersonMailJaxrsFilter extends CipherManagerJaxrsFilter {

}

package com.x.jpush.assemble.control.jaxrs;

import javax.servlet.annotation.WebFilter;

import com.x.base.core.project.jaxrs.CipherManagerUserJaxrsFilter;

@WebFilter(urlPatterns = "/jaxrs/pushbind/*", asyncSupported = true)
public class PushBindJaxrsFilter extends CipherManagerUserJaxrsFilter {

}

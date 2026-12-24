package com.x.jpush.assemble.control.jaxrs;

import javax.servlet.annotation.WebFilter;

import com.x.base.core.project.jaxrs.CipherManagerJaxrsFilter;

@WebFilter(urlPatterns = "/jaxrs/pushchannel/*", asyncSupported = true)
public class PushChannelJaxrsFilter extends CipherManagerJaxrsFilter {

}

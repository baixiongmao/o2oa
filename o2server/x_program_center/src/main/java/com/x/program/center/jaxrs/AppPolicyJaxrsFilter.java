package com.x.program.center.jaxrs;

import javax.servlet.annotation.WebFilter;

import com.x.base.core.project.jaxrs.AnonymousCipherManagerUserJaxrsFilter;

/** 查看不需要登录, 其他操作在各个 Action 中检查管理员权限. */
@WebFilter(urlPatterns = "/jaxrs/apppolicy/*", asyncSupported = true)
public class AppPolicyJaxrsFilter extends AnonymousCipherManagerUserJaxrsFilter {

}

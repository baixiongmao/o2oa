package com.x.server.console.server.web;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;

/**
 * logo 文件地址不变但内容可以更换, 默认没有缓存头时浏览器会自行缓存很久, 更换后看不到变化.
 * no-cache 表示可以缓存, 但每次使用前先核对, 没有变化时只返回 304.
 */
public class LogoCacheFilter implements Filter {

	static final List<String> URL_PATTERNS = List.of("/o2_core/o2/xDesktop/*", "/x_desktop/img/*", "/favicon.ico");

	private static final Set<String> FILES = Set.of("o2_logo.png", "logo_o2_40.png", "pic_logo_sy.png",
			"loading_home3.gif", "favicon.ico");

	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		String uri = ((HttpServletRequest) request).getRequestURI();
		if (FILES.contains(StringUtils.substringAfterLast(uri, "/"))) {
			((HttpServletResponse) response).setHeader("Cache-Control", "no-cache");
		}
		chain.doFilter(request, response);
	}

	@Override
	public void init(FilterConfig filterConfig) throws ServletException {
		// nothing
	}

	@Override
	public void destroy() {
		// nothing
	}

}

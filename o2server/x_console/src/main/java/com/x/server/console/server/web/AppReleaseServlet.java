package com.x.server.console.server.web;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.jetty.servlet.DefaultServlet;

/**
 * 下载 webroot/appRelease 中的安装包, 支持断点续传; 直接访问 /appRelease 时打开下载页.
 * <p>
 * 默认的静态文件服务会把 200M 以内的文件整个缓存在内存中, 安装包较大, 这里关闭缓存.
 */
public class AppReleaseServlet extends DefaultServlet {

	private static final long serialVersionUID = 5092847316620518374L;

	public static final String URL_PATTERN = "/appRelease/*";
	private static final String PAGE = "/x_desktop/appRelease.html";
	private static final String EXTENSION = ".apk";

	/** 默认实现优先使用 web 应用的设置, 所以在这里覆盖. */
	@Override
	public String getInitParameter(String name) {
		switch (name) {
		case "maxCacheSize":
		case "maxCachedFileSize":
		case "maxCachedFiles":
			return "0";
		case "acceptRanges":
			return "true";
		case "dirAllowed":
		case "welcomeServlets":
		case "useFileMappedBuffer":
			return "false";
		case "cacheControl":
			return "no-cache";
		default:
			return super.getInitParameter(name);
		}
	}

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {
		// /appRelease 是下载页的短地址. 只写路径, 避免经过代理时跳转到内部地址
		if (StringUtils.isEmpty(request.getPathInfo()) || StringUtils.equals(request.getPathInfo(), "/")) {
			response.setStatus(HttpServletResponse.SC_FOUND);
			response.setHeader("Location", PAGE);
			return;
		}
		if (!StringUtils.endsWith(request.getPathInfo(), EXTENSION)) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		response.setContentType("application/vnd.android.package-archive");
		response.setHeader("Content-Disposition", "attachment");
		super.doGet(request, response);
	}

}

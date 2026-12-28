package com.x.server.console.server.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.config.AppPolicy;
import com.x.base.core.project.config.Config;
import com.x.base.core.project.tools.SimpleMarkdown;

/**
 * 公开的隐私政策 /appPolicy/privacy 和权限说明 /appPolicy/permission, 不需要登录.
 * <p>
 * 应用商店审核和旧手机都可能不执行脚本, 所以直接返回完整的页面.
 */
public class AppPolicyServlet extends HttpServlet {

	private static final long serialVersionUID = 7301928465530192847L;

	public static final String URL_PATTERN = AppPolicy.PATH_PAGE + "*";

	private static final String STYLE = "body{margin:0;background:#f4f6f9;color:#1f2a37;"
			+ "font:16px/1.75 -apple-system,\"PingFang SC\",\"Microsoft YaHei\",\"Segoe UI\",Roboto,\"Noto Sans\",\"Noto Sans Khmer\",sans-serif}"
			+ "main{max-width:800px;margin:0 auto;padding:40px 48px 56px;background:#fff;box-sizing:border-box;min-height:100vh;overflow-wrap:break-word}"
			+ "h1{margin:0 0 24px;font-size:28px;line-height:1.35}h2{margin:32px 0 8px;font-size:21px;line-height:1.4}"
			+ "h3{margin:24px 0 6px;font-size:18px;line-height:1.45}h4,h5{margin:20px 0 4px;font-size:16px}"
			+ "p{margin:0 0 14px}ul,ol{margin:0 0 14px;padding-left:1.6em}li{margin:4px 0}a{color:#2d5f99}"
			+ "hr{border:0;border-top:1px solid #dfe5ec;margin:28px 0}"
			+ "table{display:block;overflow-x:auto;border-collapse:collapse;margin:0 0 16px}"
			+ "th,td{border:1px solid #dfe5ec;padding:8px 12px;text-align:left;vertical-align:top;min-width:3em}th{background:#f4f6f9}"
			+ "nav{margin:0 0 20px;font-size:14px}nav>*{margin-right:16px}nav strong{color:#667085}"
			+ "@media(max-width:600px){main{padding:24px 20px 40px}h1{font-size:24px}}";

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {
		String type = StringUtils.strip(StringUtils.defaultString(request.getPathInfo()), "/");
		AppPolicy config = AppPolicy.current();
		String language = AppPolicy.TYPES.contains(type) ? config.language(type, languages(request)) : null;
		if (language == null) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		byte[] bytes = page(config, type, language).getBytes(StandardCharsets.UTF_8);
		response.setContentType("text/html;charset=UTF-8");
		response.setHeader("Content-Language", language);
		// 同一个地址按浏览器语言返回不同内容, 修改后立即生效, 所以不缓存
		response.setHeader("Cache-Control", "no-cache");
		response.setHeader("Vary", "Accept-Language");
		response.setHeader("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src 'self'");
		response.setContentLength(bytes.length);
		response.getOutputStream().write(bytes);
	}

	private static List<String> languages(HttpServletRequest request) {
		List<String> list = new ArrayList<>();
		if (StringUtils.isNotBlank(request.getParameter("lang"))) {
			list.add(request.getParameter("lang"));
		}
		if (StringUtils.isNotBlank(request.getHeader("Accept-Language"))) {
			Collections.list(request.getLocales()).forEach(o -> list.add(o.toLanguageTag()));
		}
		return list;
	}

	private static String page(AppPolicy config, String type, String language) {
		Map<String, AppPolicy.Document> documents = config.documents(type);
		AppPolicy.Document document = documents.get(language);
		String title = SimpleMarkdown.escape(
				StringUtils.defaultIfBlank(document.getTitle(), AppPolicy.defaultTitle(type, language)));
		StringBuilder o = new StringBuilder("<!DOCTYPE html>\n<html lang=\"").append(language)
				.append("\">\n<head>\n<meta charset=\"UTF-8\">\n")
				.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n<title>").append(title)
				.append("</title>\n<style>").append(STYLE).append("</style>\n</head>\n<body>\n<main>\n");
		if (documents.size() > 1) {
			o.append("<nav>");
			for (String key : documents.keySet()) {
				String name = SimpleMarkdown.escape(languageName(key));
				if (key.equals(language)) {
					o.append("<strong>").append(name).append("</strong>");
				} else {
					o.append("<a href=\"?lang=").append(key).append("\">").append(name).append("</a>");
				}
			}
			o.append("</nav>\n");
		}
		return o.append("<h1>").append(title).append("</h1>\n").append(SimpleMarkdown.toHtml(document.getContent()))
				.append("</main>\n</body>\n</html>\n").toString();
	}

	private static String languageName(String language) {
		try {
			return StringUtils.defaultIfBlank(Config.general().getSupportedLanguages().get(language), language);
		} catch (Exception e) {
			return language;
		}
	}

}

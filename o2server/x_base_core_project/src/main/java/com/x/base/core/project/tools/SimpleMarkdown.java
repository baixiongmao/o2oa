package com.x.base.core.project.tools;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

/**
 * 把简单标记的文字转换成 html: 标题 #, 列表 - 和 1., 表格 |, 分隔线 ---, 加粗 **, 链接 [文字](地址).
 * <p>
 * 原文中的 html 全部转义, 链接只允许 http、https、mailto、tel, 结果可以直接显示在公开页面上.
 */
public class SimpleMarkdown {

	private static final Pattern HEADING = Pattern.compile("(#{1,4})\\s+(.+?)\\s*#*");
	private static final Pattern BULLET = Pattern.compile("[-*•]\\s+(.+)");
	private static final Pattern NUMBER = Pattern.compile("(\\d{1,3})[.)]\\s+(.+)");
	private static final Pattern TABLE_LINE = Pattern.compile("\\|[\\s|:-]*-[\\s|:-]*\\|");
	private static final Pattern RULE = Pattern.compile("-{3,}|\\*{3,}");
	private static final Pattern INLINE = Pattern.compile("\\*\\*(?<bold>.+?)\\*\\*"
			+ "|\\[(?<text>[^\\]]{1,300})\\]\\((?<link>(?:https?://|mailto:|tel:)[^\\s)]{1,2000})\\)"
			+ "|(?<url>https?://[\\w./?=&#%~:@!$+,;-]{0,2000}[\\w/=#&%~-])"
			+ "|(?<mail>\\b[\\w.+-]{1,64}@[\\w-]{1,63}(?:\\.[\\w-]{1,63}){1,4})", Pattern.CASE_INSENSITIVE);

	private final StringBuilder html = new StringBuilder();
	/** 还没有结束的块: p, ul, ol, table, 空表示没有 */
	private String open = "";

	private SimpleMarkdown() {
		// nothing
	}

	public static String toHtml(String text) {
		SimpleMarkdown o = new SimpleMarkdown();
		String[] lines = StringUtils.defaultString(text).split("\\r\\n|\\r|\\n");
		for (int i = 0; i < lines.length; i++) {
			o.line(lines[i].strip(), i + 1 < lines.length ? lines[i + 1].strip() : "");
		}
		o.start("");
		return o.html.toString();
	}

	private void line(String line, String next) {
		Matcher m;
		if (line.isEmpty()) {
			start("");
		} else if (RULE.matcher(line).matches()) {
			start("");
			html.append("<hr>\n");
		} else if ((m = HEADING.matcher(line)).matches()) {
			start("");
			// 页面标题是 h1, 正文从 h2 开始
			int level = m.group(1).length() + 1;
			html.append("<h").append(level).append('>').append(inline(m.group(2))).append("</h").append(level)
					.append(">\n");
		} else if ((m = BULLET.matcher(line)).matches()) {
			start("ul");
			html.append("<li>").append(inline(m.group(1))).append("</li>\n");
		} else if ((m = NUMBER.matcher(line)).matches()) {
			start("ol");
			// 中间隔了空行时也保持原来的编号
			html.append("<li value=\"").append(m.group(1)).append("\">").append(inline(m.group(2))).append("</li>\n");
		} else if (line.length() > 2 && line.startsWith("|") && line.endsWith("|")) {
			boolean first = !"table".equals(open);
			start("table");
			if (!TABLE_LINE.matcher(line).matches()) {
				row(line, first && TABLE_LINE.matcher(next).matches() ? "th" : "td");
			}
		} else {
			boolean first = !"p".equals(open);
			start("p");
			html.append(first ? "" : "<br>\n").append(inline(line));
		}
	}

	private void row(String line, String tag) {
		html.append("<tr>");
		for (String cell : line.substring(1, line.length() - 1).split("\\|", -1)) {
			html.append('<').append(tag).append('>').append(inline(cell.strip())).append("</").append(tag).append('>');
		}
		html.append("</tr>\n");
	}

	private void start(String tag) {
		if (open.equals(tag)) {
			return;
		}
		if (!open.isEmpty()) {
			html.append("</").append(open).append(">\n");
		}
		if (!tag.isEmpty()) {
			html.append('<').append(tag).append('>');
		}
		open = tag;
	}

	private static String inline(String text) {
		StringBuilder o = new StringBuilder();
		Matcher m = INLINE.matcher(text);
		int end = 0;
		while (m.find()) {
			o.append(escape(text.substring(end, m.start())));
			if (m.group("bold") != null) {
				o.append("<strong>").append(inline(m.group("bold"))).append("</strong>");
			} else if (m.group("link") != null) {
				link(o, m.group("link"), m.group("text"));
			} else if (m.group("url") != null) {
				link(o, m.group("url"), m.group("url"));
			} else {
				link(o, "mailto:" + m.group("mail"), m.group("mail"));
			}
			end = m.end();
		}
		return o.append(escape(text.substring(end))).toString();
	}

	private static void link(StringBuilder o, String url, String text) {
		o.append("<a href=\"").append(escape(url)).append("\" rel=\"noopener\">").append(escape(text)).append("</a>");
	}

	public static String escape(String text) {
		return StringUtils.replaceEach(StringUtils.defaultString(text), new String[] { "&", "<", ">", "\"", "'" },
				new String[] { "&amp;", "&lt;", "&gt;", "&quot;", "&#39;" });
	}

}

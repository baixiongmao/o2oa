package com.x.jpush.assemble.control.channel;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * 推送模板.
 *
 * <pre>
 * {{title}}  {{body.processName}}  {{body.list[0].name}}       取值
 * {{body.startTime | date:"MM-dd HH:mm"}}                      过滤器, 可以连续使用
 * {{{body.html}}}                                              不转义
 * {{#if body.priority == "高"}}...{{else if ...}}...{{else}}...{{/if}}
 * {{#each body.list}}{{@index}} {{this.name}}{{/each}}
 * {{! 注释 }}
 * </pre>
 */
public class TemplateEngine {

	/** 取值结果的转义方式. */
	public enum Escape {
		NONE, HTML, MARKDOWN
	}

	private static final int MAX_LENGTH = 200000;
	private static final String MARKDOWN_CHARS = "_*[]()~`>#+-=|{}.!\\";

	private final Escape escape;

	public TemplateEngine(Escape escape) {
		this.escape = escape;
	}

	public String render(String template, JsonObject data) throws TemplateException {
		if (StringUtils.isEmpty(template)) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		new Renderer(template, out).block(new Scope(data, null, null, 0, 0), true, null);
		return out.toString();
	}

	/** 整个模板只有一个取值时返回原始类型, 用于 json 中的数字和布尔值; 否则返回 null. */
	public static JsonElement single(String template, JsonObject data) throws TemplateException {
		String text = StringUtils.trimToEmpty(template);
		if (!text.startsWith("{{") || !text.endsWith("}}") || text.startsWith("{{#") || text.startsWith("{{{")
				|| text.indexOf("}}") != text.length() - 2) {
			return null;
		}
		Expression expression = new Expression(text.substring(2, text.length() - 2), new Scope(data, null, null, 0, 0));
		JsonElement value = expression.pipe();
		expression.end();
		return expression.typed ? value : null;
	}

	/** 计算条件, 空条件为 true. */
	public static boolean test(String condition, JsonObject data) throws TemplateException {
		if (StringUtils.isBlank(condition)) {
			return true;
		}
		Expression expression = new Expression(condition, new Scope(data, null, null, 0, 0));
		boolean value = expression.or();
		expression.end();
		return value;
	}

	private String escape(String text) {
		if (escape == Escape.HTML) {
			return html(text);
		}
		return escape == Escape.MARKDOWN ? markdown(text) : text;
	}

	static String html(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	static String markdown(String text) {
		StringBuilder sb = new StringBuilder();
		for (char c : text.toCharArray()) {
			if (MARKDOWN_CHARS.indexOf(c) >= 0) {
				sb.append('\\');
			}
			sb.append(c);
		}
		return sb.toString();
	}

	static String text(JsonElement value) {
		if (value == null || value.isJsonNull()) {
			return "";
		}
		if (value.isJsonPrimitive()) {
			JsonPrimitive p = value.getAsJsonPrimitive();
			if (p.isNumber()) {
				BigDecimal n = new BigDecimal(p.getAsString());
				return n.signum() == 0 ? "0" : n.stripTrailingZeros().toPlainString();
			}
			return p.getAsString();
		}
		return value.toString();
	}

	private static boolean truth(JsonElement value) {
		if (value == null || value.isJsonNull()) {
			return false;
		}
		if (value.isJsonArray()) {
			return value.getAsJsonArray().size() > 0;
		}
		if (value.isJsonObject()) {
			return value.getAsJsonObject().size() > 0;
		}
		JsonPrimitive p = value.getAsJsonPrimitive();
		if (p.isBoolean()) {
			return p.getAsBoolean();
		}
		return p.isNumber() ? p.getAsDouble() != 0 : StringUtils.isNotBlank(p.getAsString());
	}

	/** 变量作用域, each 循环会产生内层作用域. */
	private static class Scope {

		final JsonElement self;
		final Scope parent;
		final String key;
		final int index;
		final int size;

		Scope(JsonElement self, Scope parent, String key, int index, int size) {
			this.self = self;
			this.parent = parent;
			this.key = key;
			this.index = index;
			this.size = size;
		}

		JsonElement special(String name) throws TemplateException {
			switch (name) {
			case "@index":
				return new JsonPrimitive(index + 1);
			case "@first":
				return new JsonPrimitive(index == 0);
			case "@last":
				return new JsonPrimitive(index == size - 1);
			case "@key":
				return key == null ? JsonNull.INSTANCE : new JsonPrimitive(key);
			default:
				throw new TemplateException("模板中有不认识的变量: " + name);
			}
		}

		JsonElement lookup(String name) {
			for (Scope s = this; s != null; s = s.parent) {
				if (s.self != null && s.self.isJsonObject() && s.self.getAsJsonObject().has(name)) {
					return s.self.getAsJsonObject().get(name);
				}
			}
			return JsonNull.INSTANCE;
		}
	}

	private class Renderer {

		private final String source;
		private final StringBuilder out;
		private int pos = 0;

		Renderer(String source, StringBuilder out) {
			this.source = source;
			this.out = out;
		}

		/** 处理到所属块的结束标签为止, 返回遇到的标签内容. active 为 false 时只跳过不输出. */
		String block(Scope scope, boolean active, String owner) throws TemplateException {
			while (true) {
				int open = source.indexOf("{{", pos);
				if (open < 0) {
					if (owner != null) {
						throw new TemplateException("模板缺少结束标签 {{/" + owner + "}}");
					}
					append(source.substring(pos), active);
					pos = source.length();
					return null;
				}
				append(source.substring(pos, open), active);
				boolean raw = source.startsWith("{{{", open);
				String endMark = raw ? "}}}" : "}}";
				int close = closing(open + endMark.length(), endMark);
				String tag = source.substring(open + endMark.length(), close).trim();
				pos = close + endMark.length();
				if (raw) {
					value(tag, scope, active, true);
				} else if (tag.startsWith("!")) {
					continue;
				} else if (tag.startsWith("#if ")) {
					branch(tag.substring(4), scope, active);
				} else if (tag.startsWith("#each ")) {
					each(tag.substring(6), scope, active);
				} else if (tag.startsWith("/") || tag.equals("else") || tag.startsWith("else if ")) {
					boolean match = owner != null && (tag.equals("/" + owner)
							|| ("if".equals(owner) && tag.startsWith("else")));
					if (!match) {
						throw new TemplateException("模板标签没有对应的开始标签: {{" + tag + "}}");
					}
					return tag;
				} else if (tag.startsWith("#")) {
					throw new TemplateException("模板中有不认识的标签: {{" + tag + "}}");
				} else {
					value(tag, scope, active, false);
				}
			}
		}

		/** 查找标签结尾, 跳过引号中的内容. */
		private int closing(int from, String mark) throws TemplateException {
			char quote = 0;
			for (int i = from; i < source.length(); i++) {
				char c = source.charAt(i);
				if (quote != 0) {
					if (c == '\\') {
						i++;
					} else if (c == quote) {
						quote = 0;
					}
				} else if (source.startsWith(mark, i)) {
					return i;
				} else if (c == '"' || c == '\'') {
					quote = c;
				}
			}
			throw new TemplateException(
					"模板标签没有写完整: " + StringUtils.abbreviate(source.substring(Math.max(0, from - mark.length())), 40));
		}

		private void append(String text, boolean active) throws TemplateException {
			if (active) {
				out.append(text);
				if (out.length() > MAX_LENGTH) {
					throw new TemplateException("模板生成的内容太长");
				}
			}
		}

		private void value(String tag, Scope scope, boolean active, boolean raw) throws TemplateException {
			Expression expression = new Expression(tag, scope);
			JsonElement value = expression.pipe();
			expression.end();
			String text = text(value);
			append(raw || expression.safe ? text : escape(text), active);
		}

		private void branch(String condition, Scope scope, boolean active) throws TemplateException {
			boolean done = false;
			String next = condition;
			while (true) {
				boolean hit = !done;
				if (next != null) {
					Expression expression = new Expression(next, scope);
					boolean value = expression.or();
					expression.end();
					hit = hit && value;
				}
				String tag = block(scope, active && hit, "if");
				done = done || hit;
				if (tag.equals("/if")) {
					return;
				}
				if (next == null) {
					throw new TemplateException("{{else}} 后面只能是 {{/if}}");
				}
				next = tag.equals("else") ? null : tag.substring("else if ".length());
			}
		}

		private void each(String path, Scope scope, boolean active) throws TemplateException {
			Expression expression = new Expression(path, scope);
			JsonElement value = expression.pipe();
			expression.end();
			List<JsonElement> items = new ArrayList<>();
			List<String> keys = new ArrayList<>();
			if (value.isJsonArray()) {
				value.getAsJsonArray().forEach(items::add);
			} else if (value.isJsonObject()) {
				value.getAsJsonObject().entrySet().forEach(en -> {
					keys.add(en.getKey());
					items.add(en.getValue());
				});
			}
			int start = pos;
			if (!active || items.isEmpty()) {
				block(scope, false, "each");
				return;
			}
			for (int i = 0; i < items.size(); i++) {
				pos = start;
				block(new Scope(items.get(i), scope, keys.isEmpty() ? null : keys.get(i), i, items.size()), true,
						"each");
			}
		}
	}

	/** 取值、过滤器和条件. */
	private static class Expression {

		private final String source;
		private final Scope scope;
		private int pos = 0;
		/** 结果已经转义, 不再转义 */
		boolean safe = false;
		/** 结果要保留原始类型 */
		boolean typed = false;

		Expression(String source, Scope scope) {
			this.source = source;
			this.scope = scope;
		}

		void end() throws TemplateException {
			space();
			if (pos < source.length()) {
				throw error();
			}
		}

		private TemplateException error() {
			return new TemplateException("模板表达式有误: {{" + source.trim() + "}}");
		}

		private void space() {
			while (pos < source.length() && Character.isWhitespace(source.charAt(pos))) {
				pos++;
			}
		}

		private boolean accept(String token) {
			space();
			if (source.startsWith(token, pos)) {
				pos += token.length();
				return true;
			}
			return false;
		}

		boolean or() throws TemplateException {
			boolean value = and();
			while (accept("||")) {
				boolean right = and();
				value = value || right;
			}
			return value;
		}

		private boolean and() throws TemplateException {
			boolean value = not();
			while (accept("&&")) {
				boolean right = not();
				value = value && right;
			}
			return value;
		}

		private boolean not() throws TemplateException {
			space();
			if (source.startsWith("!", pos) && !source.startsWith("!=", pos)) {
				pos++;
				return !not();
			}
			if (accept("(")) {
				boolean value = or();
				if (!accept(")")) {
					throw error();
				}
				return value;
			}
			JsonElement left = pipe();
			for (String op : new String[] { "==", "!=", ">=", "<=", ">", "<" }) {
				if (accept(op)) {
					return compare(left, op, pipe());
				}
			}
			if (accept("contains ")) {
				JsonElement right = pipe();
				if (left.isJsonArray()) {
					for (JsonElement item : left.getAsJsonArray()) {
						if (text(item).equals(text(right))) {
							return true;
						}
					}
					return false;
				}
				return text(left).contains(text(right));
			}
			return truth(left);
		}

		private static boolean compare(JsonElement left, String op, JsonElement right) {
			String a = text(left);
			String b = text(right);
			int result;
			try {
				result = new BigDecimal(a).compareTo(new BigDecimal(b));
			} catch (NumberFormatException e) {
				result = a.compareTo(b);
			}
			switch (op) {
			case "==":
				return result == 0;
			case "!=":
				return result != 0;
			case ">=":
				return result >= 0;
			case "<=":
				return result <= 0;
			case ">":
				return result > 0;
			default:
				return result < 0;
			}
		}

		JsonElement pipe() throws TemplateException {
			JsonElement value = primary();
			space();
			while (pos < source.length() && source.charAt(pos) == '|' && !source.startsWith("||", pos)) {
				pos++;
				space();
				String name = word();
				List<JsonElement> args = new ArrayList<>();
				if (accept(":")) {
					do {
						args.add(primary());
					} while (accept(","));
				}
				value = filter(name, value, args);
				space();
			}
			return value;
		}

		private String word() throws TemplateException {
			int start = pos;
			while (pos < source.length()
					&& (Character.isLetterOrDigit(source.charAt(pos)) || "_$@-".indexOf(source.charAt(pos)) >= 0)) {
				pos++;
			}
			if (start == pos) {
				throw error();
			}
			return source.substring(start, pos);
		}

		private JsonElement primary() throws TemplateException {
			space();
			if (pos >= source.length()) {
				throw error();
			}
			char c = source.charAt(pos);
			if (c == '"' || c == '\'') {
				return new JsonPrimitive(quoted(c));
			}
			if (Character.isDigit(c) || (c == '-' && pos + 1 < source.length()
					&& Character.isDigit(source.charAt(pos + 1)))) {
				int start = pos++;
				while (pos < source.length() && (Character.isDigit(source.charAt(pos)) || source.charAt(pos) == '.')) {
					pos++;
				}
				try {
					return new JsonPrimitive(new BigDecimal(source.substring(start, pos)));
				} catch (NumberFormatException e) {
					throw error();
				}
			}
			String name = word();
			switch (name) {
			case "true":
				return new JsonPrimitive(true);
			case "false":
				return new JsonPrimitive(false);
			case "null":
				return JsonNull.INSTANCE;
			default:
				break;
			}
			JsonElement value;
			if (name.startsWith("@")) {
				value = scope.special(name);
			} else if ("this".equals(name)) {
				value = scope.self;
			} else {
				value = scope.lookup(name);
			}
			while (pos < source.length()) {
				if (source.charAt(pos) == '.') {
					pos++;
					value = child(value, word());
				} else if (source.charAt(pos) == '[') {
					pos++;
					JsonElement key = primary();
					if (!accept("]")) {
						throw error();
					}
					value = child(value, text(key));
				} else {
					break;
				}
			}
			return value == null ? JsonNull.INSTANCE : value;
		}

		private String quoted(char quote) throws TemplateException {
			StringBuilder sb = new StringBuilder();
			for (pos++; pos < source.length(); pos++) {
				char c = source.charAt(pos);
				if (c == '\\' && pos + 1 < source.length()) {
					char n = source.charAt(++pos);
					sb.append(n == 'n' ? '\n' : n);
				} else if (c == quote) {
					pos++;
					return sb.toString();
				} else {
					sb.append(c);
				}
			}
			throw error();
		}

		private static JsonElement child(JsonElement value, String name) {
			if (value != null && value.isJsonObject() && value.getAsJsonObject().has(name)) {
				return value.getAsJsonObject().get(name);
			}
			if (value != null && value.isJsonArray()) {
				JsonArray array = value.getAsJsonArray();
				if (StringUtils.isNumeric(name) && name.length() < 6 && Integer.parseInt(name) < array.size()) {
					return array.get(Integer.parseInt(name));
				}
				if ("length".equals(name)) {
					return new JsonPrimitive(array.size());
				}
			}
			return JsonNull.INSTANCE;
		}

		private JsonElement filter(String name, JsonElement value, List<JsonElement> args) throws TemplateException {
			String text = text(value);
			String first = args.isEmpty() ? "" : text(args.get(0));
			String second = args.size() < 2 ? "" : text(args.get(1));
			typed = false;
			switch (name) {
			case "default":
				return truth(value) || (value.isJsonPrimitive() && !value.getAsJsonPrimitive().isString()) ? value
						: new JsonPrimitive(first);
			case "name":
				return names(value);
			case "date":
				return new JsonPrimitive(date(text, first, second));
			case "truncate":
				return new JsonPrimitive(truncate(text, first, args.size() < 2 ? "…" : second));
			case "upper":
				return new JsonPrimitive(text.toUpperCase());
			case "lower":
				return new JsonPrimitive(text.toLowerCase());
			case "trim":
				return new JsonPrimitive(text.trim());
			case "replace":
				return new JsonPrimitive(first.isEmpty() ? text : text.replace(first, second));
			case "map":
				return new JsonPrimitive(map(text, args));
			case "join":
				return join(value, args.isEmpty() ? "、" : first);
			case "length":
				return new JsonPrimitive(value.isJsonArray() ? value.getAsJsonArray().size() : text.length());
			case "plain":
				return new JsonPrimitive(plain(text));
			case "urlencode":
				return new JsonPrimitive(URLEncoder.encode(text, StandardCharsets.UTF_8));
			case "html":
				safe = true;
				return new JsonPrimitive(html(text));
			case "markdown":
				safe = true;
				return new JsonPrimitive(markdown(text));
			case "raw":
				safe = true;
				return value;
			case "number":
				typed = true;
				return number(text);
			case "bool":
				typed = true;
				return new JsonPrimitive(truth(value) && !"false".equalsIgnoreCase(text));
			case "json":
				typed = true;
				safe = true;
				return value;
			default:
				throw new TemplateException("模板中有不认识的过滤器: " + name);
			}
		}

		private static JsonElement number(String text) {
			try {
				return new JsonPrimitive(new BigDecimal(text.trim()));
			} catch (NumberFormatException e) {
				return new JsonPrimitive(0);
			}
		}

		/** 张三@zhangsan@P 取 张三. */
		private static JsonElement names(JsonElement value) {
			if (value.isJsonArray()) {
				JsonArray array = new JsonArray();
				value.getAsJsonArray().forEach(o -> array.add(names(o)));
				return array;
			}
			return new JsonPrimitive(StringUtils.substringBefore(text(value), "@"));
		}

		private static JsonElement join(JsonElement value, String separator) {
			if (!value.isJsonArray()) {
				return value;
			}
			List<String> list = new ArrayList<>();
			value.getAsJsonArray().forEach(o -> list.add(text(o)));
			return new JsonPrimitive(String.join(separator, list));
		}

		/** map:"1=高","2=低","*=普通" */
		private static String map(String text, List<JsonElement> args) {
			String other = text;
			for (JsonElement arg : args) {
				String pair = text(arg);
				String key = StringUtils.substringBefore(pair, "=");
				if (key.equals(text)) {
					return StringUtils.substringAfter(pair, "=");
				}
				if ("*".equals(key)) {
					other = StringUtils.substringAfter(pair, "=");
				}
			}
			return other;
		}

		private static String truncate(String text, String size, String suffix) throws TemplateException {
			if (!StringUtils.isNumeric(size) || size.length() > 6) {
				throw new TemplateException("truncate 需要写明长度, 例如 truncate:50");
			}
			int max = Integer.parseInt(size);
			if (text.codePointCount(0, text.length()) <= max) {
				return text;
			}
			return text.substring(0, text.offsetByCodePoints(0, max)) + suffix;
		}

		private static String date(String text, String format, String zone) throws TemplateException {
			if (StringUtils.isBlank(text)) {
				return "";
			}
			Date date = parse(text);
			if (date == null) {
				return text;
			}
			try {
				SimpleDateFormat out = new SimpleDateFormat(StringUtils.defaultIfBlank(format, "yyyy-MM-dd HH:mm"));
				if (StringUtils.isNotBlank(zone)) {
					out.setTimeZone(TimeZone
							.getTimeZone(zone.startsWith("+") || zone.startsWith("-") ? "GMT" + zone : zone));
				}
				return out.format(date);
			} catch (IllegalArgumentException e) {
				throw new TemplateException("日期格式有误: " + format);
			}
		}

		private static Date parse(String text) {
			for (String pattern : new String[] { "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ssXXX",
					"yyyy-MM-dd HH:mm", "yyyy-MM-dd" }) {
				SimpleDateFormat in = new SimpleDateFormat(pattern);
				in.setLenient(false);
				ParsePosition position = new ParsePosition(0);
				Date date = in.parse(text, position);
				if (date != null && position.getIndex() == text.length()) {
					return date;
				}
			}
			if (StringUtils.isNumeric(text) && text.length() >= 12 && text.length() <= 14) {
				return new Date(Long.parseLong(text));
			}
			return null;
		}
	}

	/** 去掉 html 标签, 还原转义字符. */
	static String plain(String text) {
		return text.replaceAll("(?i)<br\\s*/?>|</p>|</div>", "\n").replaceAll("<[^>]*>", "").replace("&nbsp;", " ")
				.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
				.replace("&amp;", "&").trim();
	}

}

package com.x.program.center.jaxrs.apppolicy;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.config.AppPolicy;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.tools.SimpleMarkdown;

/** 查看, 不需要登录. 没有对应的语言时返回其他语言. */
class ActionGet extends BaseAction {

	ActionResult<Wo> execute(String type, String language) throws Exception {
		if (!AppPolicy.TYPES.contains(type)) {
			throw new ExceptionAppPolicy("类型只能是 privacy 或 permission.");
		}
		AppPolicy config = AppPolicy.current();
		Wo wo = new Wo();
		wo.setType(type);
		wo.setLanguages(new ArrayList<>(config.documents(type).keySet()));
		String key = config.language(type, List.of(StringUtils.defaultString(language)));
		wo.setExists(key != null);
		if (key != null) {
			AppPolicy.Document document = config.documents(type).get(key);
			wo.setLanguage(key);
			wo.setTitle(StringUtils.defaultIfBlank(document.getTitle(), AppPolicy.defaultTitle(type, key)));
			wo.setHtml(SimpleMarkdown.toHtml(document.getContent()));
			wo.setUrl(AppPolicy.PATH_PAGE + type + "?lang=" + key);
			wo.setUpdateTime(document.getUpdateTime());
		}
		ActionResult<Wo> result = new ActionResult<>();
		result.setData(wo);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 3647586920193847560L;

		@FieldDescribe("类型: privacy 隐私政策, permission 权限说明")
		private String type;
		@FieldDescribe("是否已经填写")
		private Boolean exists;
		@FieldDescribe("实际返回的语言")
		private String language;
		@FieldDescribe("已经填写的语言")
		private List<String> languages;
		@FieldDescribe("标题")
		private String title;
		@FieldDescribe("内容, html")
		private String html;
		@FieldDescribe("公开页面的地址, 前面加上 OA 的访问地址")
		private String url;
		@FieldDescribe("修改时间, 可以用来判断是否需要用户重新同意")
		private String updateTime;

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public Boolean getExists() {
			return exists;
		}

		public void setExists(Boolean exists) {
			this.exists = exists;
		}

		public String getLanguage() {
			return language;
		}

		public void setLanguage(String language) {
			this.language = language;
		}

		public List<String> getLanguages() {
			return languages;
		}

		public void setLanguages(List<String> languages) {
			this.languages = languages;
		}

		public String getTitle() {
			return title;
		}

		public void setTitle(String title) {
			this.title = title;
		}

		public String getHtml() {
			return html;
		}

		public void setHtml(String html) {
			this.html = html;
		}

		public String getUrl() {
			return url;
		}

		public void setUrl(String url) {
			this.url = url;
		}

		public String getUpdateTime() {
			return updateTime;
		}

		public void setUpdateTime(String updateTime) {
			this.updateTime = updateTime;
		}

	}

}

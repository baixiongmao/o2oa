package com.x.program.center.jaxrs.apppolicy;

import com.google.gson.JsonElement;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.tools.SimpleMarkdown;

/** 按公开页面的格式转换, 不保存. */
class ActionPreview extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setHtml(SimpleMarkdown.toHtml(wi.getContent()));
		result.setData(wo);
		return result;
	}

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = 1092837465564738291L;

		@FieldDescribe("内容, 使用简单标记")
		private String content;

		public String getContent() {
			return content;
		}

		public void setContent(String content) {
			this.content = content;
		}

	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 8374650192837465012L;

		@FieldDescribe("转换后的 html")
		private String html;

		public String getHtml() {
			return html;
		}

		public void setHtml(String html) {
			this.html = html;
		}

	}

}

package com.x.program.center.jaxrs.weblogo;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;

class ActionList extends BaseAction {

	ActionResult<List<Wo>> execute(EffectivePerson effectivePerson) throws Exception {
		ActionResult<List<Wo>> result = new ActionResult<>();
		checkManager(effectivePerson);
		LogoStore store = new LogoStore();
		List<Wo> wos = new ArrayList<>();
		for (LogoType type : LogoType.values()) {
			Wo wo = new Wo();
			wo.setName(type.key());
			wo.setCustomized(store.customized(type));
			wo.setMime(type.mime());
			wo.setFileList(store.webFiles(type));
			byte[] bytes = store.read(type);
			wo.setValue(bytes == null ? "" : Base64.getEncoder().encodeToString(bytes));
			wos.add(wo);
		}
		result.setData(wos);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 2210836428834211752L;

		@FieldDescribe("logo 位置")
		private String name;

		@FieldDescribe("是否已自定义")
		private Boolean customized;

		@FieldDescribe("图片类型")
		private String mime;

		@FieldDescribe("当前图片, base64 编码")
		private String value;

		@FieldDescribe("web 服务下的文件路径, 用于刷新浏览器缓存")
		private List<String> fileList;

		public List<String> getFileList() {
			return fileList;
		}

		public void setFileList(List<String> fileList) {
			this.fileList = fileList;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public Boolean getCustomized() {
			return customized;
		}

		public void setCustomized(Boolean customized) {
			this.customized = customized;
		}

		public String getMime() {
			return mime;
		}

		public void setMime(String mime) {
			this.mime = mime;
		}

		public String getValue() {
			return value;
		}

		public void setValue(String value) {
			this.value = value;
		}

	}

}

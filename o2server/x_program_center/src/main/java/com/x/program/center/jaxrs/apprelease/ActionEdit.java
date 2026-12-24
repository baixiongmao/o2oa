package com.x.program.center.jaxrs.apprelease;

import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WoId;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;

/** 修改更新内容、自定义字段、是否强制更新, 下架或重新上架. 版本和安装包发布后不能修改. */
class ActionEdit extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionEdit.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, String id, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		checkNotes(wi.getNotes());
		AppRelease release = new AppReleaseStore().edit(id, StringUtils.trim(wi.getNotes()), custom(wi.getCustom()),
				wi.getForce(), wi.getEnable());
		LOGGER.info("{} 修改了 App 发布记录: {} {}({}), 生效: {}, 强制: {}.", effectivePerson.getDistinguishedName(),
				release.getPlatform(), release.getVersion(), release.getBuild(), release.getEnable(),
				release.getForce());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setId(id);
		result.setData(wo);
		return result;
	}

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = 8206471935518264073L;

		@FieldDescribe("更新内容, 为空不修改")
		private String notes;
		@FieldDescribe("自定义字段, 名称和内容都是文本, 为空不修改, 空对象表示清除")
		private Map<String, String> custom;
		@FieldDescribe("是否强制更新, 为空不修改")
		private Boolean force;
		@FieldDescribe("是否生效, 为空不修改")
		private Boolean enable;

		public String getNotes() {
			return notes;
		}

		public void setNotes(String notes) {
			this.notes = notes;
		}

		public Map<String, String> getCustom() {
			return custom;
		}

		public void setCustom(Map<String, String> custom) {
			this.custom = custom;
		}

		public Boolean getForce() {
			return force;
		}

		public void setForce(Boolean force) {
			this.force = force;
		}

		public Boolean getEnable() {
			return enable;
		}

		public void setEnable(Boolean enable) {
			this.enable = enable;
		}

	}

	public static class Wo extends WoId {

		private static final long serialVersionUID = 5913740286613507248L;

	}

}

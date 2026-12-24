package com.x.program.center.jaxrs.apprelease;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;

/** 检查更新, 不需要登录, 只返回公开的内容. */
class ActionCheck extends BaseAction {

	ActionResult<Wo> execute(String platform, Long build) throws Exception {
		ActionResult<Wo> result = new ActionResult<>();
		result.setData(check(new AppReleaseStore().list(), StringUtils.lowerCase(platform), build));
		return result;
	}

	static Wo check(List<AppRelease> list, String platform, Long build) {
		Wo wo = new Wo();
		wo.setHasUpdate(false);
		wo.setForceUpdate(false);
		AppRelease latest = AppReleaseStore.latest(list, platform);
		if (latest == null) {
			return wo;
		}
		wo.setHasUpdate(latest.getBuild() > build);
		// 中间跳过的版本有强制更新时, 也要强制
		wo.setForceUpdate(list.stream()
				.anyMatch(o -> StringUtils.equals(o.getPlatform(), platform) && BooleanUtils.isTrue(o.getEnable())
						&& BooleanUtils.isTrue(o.getForce()) && o.getBuild() > build));
		wo.setVersion(latest.getVersion());
		wo.setBuild(latest.getBuild());
		wo.setNotes(latest.getNotes());
		// 没有填写时返回空对象, App 不用判断
		wo.setCustom(latest.getCustom() == null ? new LinkedHashMap<>() : latest.getCustom());
		wo.setDownloadUrl(latest.getDownloadUrl());
		wo.setSize(latest.getSize());
		wo.setSha256(latest.getSha256());
		wo.setPublishTime(latest.getCreateTime());
		return wo;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 1094728365519038274L;

		@FieldDescribe("是否有新版本")
		private Boolean hasUpdate;
		@FieldDescribe("是否必须更新")
		private Boolean forceUpdate;
		@FieldDescribe("最新版本号")
		private String version;
		@FieldDescribe("最新构建号")
		private Long build;
		@FieldDescribe("更新内容")
		private String notes;
		@FieldDescribe("自定义字段, 名称和内容都是文本, 没有填写时为空对象")
		private Map<String, String> custom;
		@FieldDescribe("下载地址, 以 / 开头时前面加上 OA 的访问地址")
		private String downloadUrl;
		@FieldDescribe("安装包大小, 字节")
		private Long size;
		@FieldDescribe("安装包的 SHA-256")
		private String sha256;
		@FieldDescribe("发布时间")
		private String publishTime;

		public Boolean getHasUpdate() {
			return hasUpdate;
		}

		public void setHasUpdate(Boolean hasUpdate) {
			this.hasUpdate = hasUpdate;
		}

		public Boolean getForceUpdate() {
			return forceUpdate;
		}

		public void setForceUpdate(Boolean forceUpdate) {
			this.forceUpdate = forceUpdate;
		}

		public String getVersion() {
			return version;
		}

		public void setVersion(String version) {
			this.version = version;
		}

		public Long getBuild() {
			return build;
		}

		public void setBuild(Long build) {
			this.build = build;
		}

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

		public String getDownloadUrl() {
			return downloadUrl;
		}

		public void setDownloadUrl(String downloadUrl) {
			this.downloadUrl = downloadUrl;
		}

		public Long getSize() {
			return size;
		}

		public void setSize(Long size) {
			this.size = size;
		}

		public String getSha256() {
			return sha256;
		}

		public void setSha256(String sha256) {
			this.sha256 = sha256;
		}

		public String getPublishTime() {
			return publishTime;
		}

		public void setPublishTime(String publishTime) {
			this.publishTime = publishTime;
		}

	}

}

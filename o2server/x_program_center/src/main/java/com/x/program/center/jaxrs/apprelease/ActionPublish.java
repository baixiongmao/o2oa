package com.x.program.center.jaxrs.apprelease;

import java.util.Date;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import com.google.gson.JsonElement;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WoId;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.tools.DateTools;

/** 发布新版本. */
class ActionPublish extends BaseAction {

	private static final Logger LOGGER = LoggerFactory.getLogger(ActionPublish.class);

	ActionResult<Wo> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
		checkManager(effectivePerson);
		Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
		if (!StringUtils.equalsAny(wi.getPlatform(), AppReleaseStore.ANDROID, AppReleaseStore.IOS)) {
			throw new ExceptionAppRelease("平台只能是 android 或 ios.");
		}
		checkNotes(wi.getNotes());
		Map<String, String> custom = custom(wi.getCustom());
		AppReleaseStore store = new AppReleaseStore();
		AppRelease release = new AppRelease();
		release.setVersion(StringUtils.trimToEmpty(wi.getVersion()));
		release.setBuild(wi.getBuild());
		if (StringUtils.isNotEmpty(wi.getUploadId())) {
			if (!AppReleaseStore.ANDROID.equals(wi.getPlatform())) {
				throw new ExceptionAppRelease("iOS 不能直接安装上传的文件, 请填写 App Store 或 TestFlight 地址.");
			}
			// 与安装包不一致时 App 会一直提示更新, 所以以安装包中的为准
			ApkInfo info = ApkInfo.read(store.temp(wi.getUploadId()).toFile());
			release.setVersion(StringUtils.defaultIfBlank(info.version, release.getVersion()));
			release.setBuild(info.build == null ? release.getBuild() : info.build);
			release.setPackageName(info.packageName);
		} else {
			String url = StringUtils.trimToEmpty(wi.getDownloadUrl());
			if (!url.matches("(?i)(https?|itms-services)://\\S{1,2000}")) {
				throw new ExceptionAppRelease("请上传安装包, 或填写以 http:// 或 https:// 开头的下载地址.");
			}
			release.setDownloadUrl(url);
		}
		if (!release.getVersion().matches("[0-9A-Za-z][0-9A-Za-z._+-]{0,49}")) {
			throw new ExceptionAppRelease("版本号只能使用字母、数字和 . _ + -, 例如 1.2.0");
		}
		if (release.getBuild() == null || release.getBuild() <= 0) {
			throw new ExceptionAppRelease("构建号必须是大于 0 的整数.");
		}
		release.setId(UUID.randomUUID().toString());
		release.setPlatform(wi.getPlatform());
		release.setNotes(StringUtils.trimToEmpty(wi.getNotes()));
		release.setCustom(custom);
		release.setForce(BooleanUtils.isTrue(wi.getForce()));
		release.setEnable(true);
		release.setCreator(effectivePerson.getDistinguishedName());
		release.setCreateTime(DateTools.format(new Date()));
		store.publish(release, wi.getUploadId());
		LOGGER.info("{} 发布了 App 新版本: {} {}({}).", effectivePerson.getDistinguishedName(), release.getPlatform(),
				release.getVersion(), release.getBuild());
		ActionResult<Wo> result = new ActionResult<>();
		Wo wo = new Wo();
		wo.setId(release.getId());
		result.setData(wo);
		return result;
	}

	public static class Wi extends GsonPropertyObject {

		private static final long serialVersionUID = 4418037265901827364L;

		@FieldDescribe("平台: android, ios")
		private String platform;
		@FieldDescribe("上传安装包后返回的标识")
		private String uploadId;
		@FieldDescribe("没有上传安装包时使用的下载地址")
		private String downloadUrl;
		@FieldDescribe("版本号, 能从安装包读取时以安装包为准")
		private String version;
		@FieldDescribe("构建号, 能从安装包读取时以安装包为准")
		private Long build;
		@FieldDescribe("更新内容")
		private String notes;
		@FieldDescribe("自定义字段, 名称和内容都是文本")
		private Map<String, String> custom;
		@FieldDescribe("是否强制更新")
		private Boolean force;

		public String getPlatform() {
			return platform;
		}

		public void setPlatform(String platform) {
			this.platform = platform;
		}

		public String getUploadId() {
			return uploadId;
		}

		public void setUploadId(String uploadId) {
			this.uploadId = uploadId;
		}

		public String getDownloadUrl() {
			return downloadUrl;
		}

		public void setDownloadUrl(String downloadUrl) {
			this.downloadUrl = downloadUrl;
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

		public Boolean getForce() {
			return force;
		}

		public void setForce(Boolean force) {
			this.force = force;
		}

	}

	public static class Wo extends WoId {

		private static final long serialVersionUID = 2750916384402718365L;

	}

}

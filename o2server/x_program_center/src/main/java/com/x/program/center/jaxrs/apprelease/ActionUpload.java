package com.x.program.center.jaxrs.apprelease;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;

/** 上传 apk 并读取版本, 这时还没有发布. */
class ActionUpload extends BaseAction {

	ActionResult<Wo> execute(EffectivePerson effectivePerson, InputStream in) throws Exception {
		checkManager(effectivePerson);
		if (in == null) {
			throw new ExceptionAppRelease("请选择安装包.");
		}
		AppReleaseStore store = new AppReleaseStore();
		String id = store.upload(in);
		Path path = store.temp(id);
		Wo wo = new Wo();
		try {
			ApkInfo info = ApkInfo.read(path.toFile());
			wo.setPackageName(StringUtils.defaultString(info.packageName));
			wo.setVersion(StringUtils.defaultString(info.version));
			wo.setBuild(info.build);
		} catch (ExceptionAppRelease e) {
			store.deleteTemp(id);
			throw e;
		}
		wo.setUploadId(id);
		wo.setSize(Files.size(path));
		ActionResult<Wo> result = new ActionResult<>();
		result.setData(wo);
		return result;
	}

	public static class Wo extends GsonPropertyObject {

		private static final long serialVersionUID = 6127530948817263540L;

		@FieldDescribe("安装包标识, 发布时使用")
		private String uploadId;
		@FieldDescribe("应用包名")
		private String packageName;
		@FieldDescribe("安装包中的版本号, 读不到时为空")
		private String version;
		@FieldDescribe("安装包中的构建号, 读不到时为空")
		private Long build;
		@FieldDescribe("大小, 字节")
		private Long size;

		public String getUploadId() {
			return uploadId;
		}

		public void setUploadId(String uploadId) {
			this.uploadId = uploadId;
		}

		public String getPackageName() {
			return packageName;
		}

		public void setPackageName(String packageName) {
			this.packageName = packageName;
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

		public Long getSize() {
			return size;
		}

		public void setSize(Long size) {
			this.size = size;
		}

	}

}

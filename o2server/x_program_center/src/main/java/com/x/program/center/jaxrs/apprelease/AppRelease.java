package com.x.program.center.jaxrs.apprelease;

import java.util.Map;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;

/** 一次发布. */
public class AppRelease extends GsonPropertyObject {

	private static final long serialVersionUID = 1530872946610283745L;

	@FieldDescribe("标识")
	private String id;
	@FieldDescribe("平台: android, ios")
	private String platform;
	@FieldDescribe("版本号")
	private String version;
	@FieldDescribe("构建号, 用来判断新旧")
	private Long build;
	@FieldDescribe("更新内容")
	private String notes;
	@FieldDescribe("自定义字段, 名称和内容都是文本")
	private Map<String, String> custom;
	@FieldDescribe("是否强制更新")
	private Boolean force;
	@FieldDescribe("是否生效, 下架后为 false")
	private Boolean enable;
	@FieldDescribe("下载地址, 上传的安装包以 / 开头, 使用外部地址时是完整地址")
	private String downloadUrl;
	@FieldDescribe("安装包大小, 字节")
	private Long size;
	@FieldDescribe("安装包的 SHA-256")
	private String sha256;
	@FieldDescribe("应用包名")
	private String packageName;
	@FieldDescribe("发布人")
	private String creator;
	@FieldDescribe("发布时间")
	private String createTime;

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getPlatform() {
		return platform;
	}

	public void setPlatform(String platform) {
		this.platform = platform;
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

	public Boolean getEnable() {
		return enable;
	}

	public void setEnable(Boolean enable) {
		this.enable = enable;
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

	public String getPackageName() {
		return packageName;
	}

	public void setPackageName(String packageName) {
		this.packageName = packageName;
	}

	public String getCreator() {
		return creator;
	}

	public void setCreator(String creator) {
		this.creator = creator;
	}

	public String getCreateTime() {
		return createTime;
	}

	public void setCreateTime(String createTime) {
		this.createTime = createTime;
	}

}

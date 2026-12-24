package com.x.base.core.project.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.tools.BaseTools;

/**
 * 发送验证码的邮箱, 以及登录时绑定邮箱和邮件重置密码的开关, 保存在 config/personMail.json.
 * <p>
 * 文件修改后自动重新读取, 不需要重启.
 */
public class PersonMail extends ConfigObject {

	private static final long serialVersionUID = 3817402956610284471L;

	public static final String PATH_CONFIG = "config/personMail.json";

	/** 登录时不要求绑定邮箱 */
	public static final String BIND_OFF = "off";
	/** 登录时提示绑定, 可以跳过 */
	public static final String BIND_OPTIONAL = "optional";
	/** 绑定后才可以登录 */
	public static final String BIND_REQUIRED = "required";

	public static final String SECURITY_SSL = "ssl";
	public static final String SECURITY_STARTTLS = "starttls";
	public static final String SECURITY_NONE = "none";

	private static PersonMail instance;
	private static long loadedTime = -1L;
	private static long loadedSize = -1L;

	@FieldDescribe("是否启用邮件重置密码.")
	private Boolean resetEnable;
	@FieldDescribe("登录时绑定邮箱: off 不要求, optional 可以跳过, required 必须绑定.")
	private String bindMode;
	@FieldDescribe("smtp 主机.")
	private String host;
	@FieldDescribe("smtp 端口.")
	private Integer port;
	@FieldDescribe("加密方式: ssl, starttls, none.")
	private String security;
	@FieldDescribe("smtp 用户名, 为空则不认证.")
	private String username;
	@FieldDescribe("smtp 密码.")
	private String password;
	@FieldDescribe("发件人地址, 为空使用用户名.")
	private String from;
	@FieldDescribe("发件人名称, 为空使用系统名称.")
	private String fromName;

	public static synchronized PersonMail current() throws IOException {
		Path path = path();
		if (!Files.isRegularFile(path)) {
			instance = null;
			return new PersonMail();
		}
		long time = Files.getLastModifiedTime(path).toMillis();
		long size = Files.size(path);
		if (instance == null || time != loadedTime || size != loadedSize) {
			PersonMail o = XGsonBuilder.instance().fromJson(Files.readString(path, StandardCharsets.UTF_8),
					PersonMail.class);
			instance = o == null ? new PersonMail() : o;
			loadedTime = time;
			loadedSize = size;
		}
		return instance;
	}

	/** 先写临时文件再替换, 避免其他应用读到写了一半的配置. */
	public static synchronized void save(PersonMail config) throws IOException {
		Path path = path();
		Files.createDirectories(path.getParent());
		Path temp = path.resolveSibling(path.getFileName() + ".tmp");
		Files.writeString(temp, XGsonBuilder.toJson(config), StandardCharsets.UTF_8);
		Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		instance = null;
	}

	private static Path path() {
		return Paths.get(BaseTools.getBasePath(), PATH_CONFIG);
	}

	/** 发件邮箱是否已经填写. */
	public boolean configured() {
		return StringUtils.isNoneBlank(getHost(), getFrom());
	}

	/** 使用 ldap 认证时密码不在本系统中, 不能重置. */
	public boolean resetEnabled() throws Exception {
		return configured() && BooleanUtils.isTrue(resetEnable)
				&& BooleanUtils.isNotTrue(Config.token().getLdapAuth().getEnable());
	}

	/** 实际生效的绑定方式. 发件邮箱没有填写时无法发送验证码, 不要求绑定, 避免所有人都不能登录. */
	public String activeBindMode() {
		return configured() ? getBindMode() : BIND_OFF;
	}

	public Boolean getResetEnable() {
		return BooleanUtils.isTrue(resetEnable);
	}

	public void setResetEnable(Boolean resetEnable) {
		this.resetEnable = resetEnable;
	}

	public String getBindMode() {
		return StringUtils.equalsAny(bindMode, BIND_OPTIONAL, BIND_REQUIRED) ? bindMode : BIND_OFF;
	}

	public void setBindMode(String bindMode) {
		this.bindMode = bindMode;
	}

	public String getHost() {
		return StringUtils.trimToEmpty(host);
	}

	public void setHost(String host) {
		this.host = host;
	}

	public Integer getPort() {
		if (port != null && port > 0) {
			return port;
		}
		if (SECURITY_SSL.equals(getSecurity())) {
			return 465;
		}
		return SECURITY_STARTTLS.equals(getSecurity()) ? 587 : 25;
	}

	public void setPort(Integer port) {
		this.port = port;
	}

	public String getSecurity() {
		return StringUtils.equalsAny(security, SECURITY_STARTTLS, SECURITY_NONE) ? security : SECURITY_SSL;
	}

	public void setSecurity(String security) {
		this.security = security;
	}

	public String getUsername() {
		return StringUtils.trimToEmpty(username);
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return StringUtils.defaultString(password);
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getFrom() {
		return StringUtils.defaultIfBlank(StringUtils.trim(from), getUsername());
	}

	public void setFrom(String from) {
		this.from = from;
	}

	public String getFromName() {
		return StringUtils.trimToEmpty(fromName);
	}

	public void setFromName(String fromName) {
		this.fromName = fromName;
	}

}

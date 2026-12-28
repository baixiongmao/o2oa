package com.x.base.core.project.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.tools.BaseTools;

/**
 * App 的隐私政策和权限说明, 保存在 config/appPolicy.json, 不需要登录就可以查看.
 * <p>
 * 文件修改后自动重新读取, 不需要重启.
 */
public class AppPolicy extends ConfigObject {

	private static final long serialVersionUID = 2748190365527104836L;

	public static final String PATH_CONFIG = "config/appPolicy.json";

	public static final String PRIVACY = "privacy";
	public static final String PERMISSION = "permission";
	public static final List<String> TYPES = List.of(PRIVACY, PERMISSION);

	/** 公开页面的地址, 后面加上类型 */
	public static final String PATH_PAGE = "/appPolicy/";

	private static AppPolicy instance;
	private static long loadedTime = -1L;
	private static long loadedSize = -1L;

	@FieldDescribe("内容, 按类型 (privacy, permission) 和语言保存.")
	private LinkedHashMap<String, LinkedHashMap<String, Document>> documents;

	public static synchronized AppPolicy current() throws IOException {
		Path path = path();
		if (!Files.isRegularFile(path)) {
			instance = null;
			return new AppPolicy();
		}
		long time = Files.getLastModifiedTime(path).toMillis();
		long size = Files.size(path);
		if (instance == null || time != loadedTime || size != loadedSize) {
			AppPolicy o = XGsonBuilder.instance().fromJson(Files.readString(path, StandardCharsets.UTF_8),
					AppPolicy.class);
			instance = o == null ? new AppPolicy() : o;
			loadedTime = time;
			loadedSize = size;
		}
		return instance;
	}

	/** 先写临时文件再替换, 避免其他应用读到写了一半的配置. */
	public static synchronized void save(AppPolicy config) throws IOException {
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

	public LinkedHashMap<String, LinkedHashMap<String, Document>> getDocuments() {
		return documents == null ? new LinkedHashMap<>() : documents;
	}

	public void setDocuments(LinkedHashMap<String, LinkedHashMap<String, Document>> documents) {
		this.documents = documents;
	}

	/** 某个类型各个语言的内容. */
	public Map<String, Document> documents(String type) {
		Map<String, Document> map = getDocuments().get(type);
		return map == null ? new LinkedHashMap<>() : map;
	}

	/** 选择语言: 先找完全相同的, 再找同一种语言的, 都没有时使用英文或第一个. 没有内容时返回 null. */
	public String language(String type, List<String> languages) {
		Map<String, Document> map = documents(type);
		for (String language : languages) {
			String name = StringUtils.replaceChars(StringUtils.defaultString(language), '_', '-');
			for (String key : map.keySet()) {
				if (key.equalsIgnoreCase(name)) {
					return key;
				}
			}
			for (String key : map.keySet()) {
				if (primary(key).equalsIgnoreCase(primary(name))) {
					return key;
				}
			}
		}
		return map.keySet().stream().filter(o -> primary(o).equalsIgnoreCase("en")).findFirst()
				.orElse(map.keySet().stream().findFirst().orElse(null));
	}

	private static String primary(String language) {
		return StringUtils.substringBefore(language, "-");
	}

	/** 没有填写标题时使用. */
	public static String defaultTitle(String type, String language) {
		boolean privacy = PRIVACY.equals(type);
		switch (StringUtils.lowerCase(primary(StringUtils.defaultString(language)))) {
		case "zh":
			return privacy ? "隐私政策" : "应用权限说明";
		case "es":
			return privacy ? "Política de privacidad" : "Permisos de la aplicación";
		default:
			return privacy ? "Privacy Policy" : "App Permissions";
		}
	}

	public static class Document extends GsonPropertyObject {

		private static final long serialVersionUID = 6602918475530917264L;

		@FieldDescribe("标题")
		private String title;
		@FieldDescribe("内容, 使用简单标记")
		private String content;
		@FieldDescribe("修改时间")
		private String updateTime;

		public String getTitle() {
			return title;
		}

		public void setTitle(String title) {
			this.title = title;
		}

		public String getContent() {
			return content;
		}

		public void setContent(String content) {
			this.content = content;
		}

		public String getUpdateTime() {
			return updateTime;
		}

		public void setUpdateTime(String updateTime) {
			this.updateTime = updateTime;
		}

	}

}

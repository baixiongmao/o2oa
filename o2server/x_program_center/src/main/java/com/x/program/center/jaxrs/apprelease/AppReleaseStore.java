package com.x.program.center.jaxrs.apprelease;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.codec.binary.Hex;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import com.x.base.core.project.config.Config;
import com.x.base.core.project.gson.XGsonBuilder;

/**
 * 发布记录保存在 config/appRelease.json; 安装包保存在 webroot/appRelease, 由 web 服务提供下载, 升级时不会被覆盖.
 * <p>
 * 每个版本的安装包在以记录标识命名的目录中, 文件名相同也不会互相影响.
 * <p>
 * 上传后还没有发布的安装包放在 local/temp/appRelease, 不能下载, 超过一天自动清理.
 */
class AppReleaseStore {

	static final String ANDROID = "android";
	static final String IOS = "ios";

	private static final String FOLDER = "appRelease";
	private static final long MAX_SIZE = 1024L * 1024 * 1024;
	private static final long TEMP_EXPIRE = 24 * 60 * 60 * 1000L;
	/** 发布和修改同一时间只允许一个 */
	private static final Object LOCK = new Object();

	private final Path file;
	private final Path web;
	private final Path temp;

	AppReleaseStore() throws Exception {
		this(Paths.get(Config.base()));
	}

	AppReleaseStore(Path base) {
		this.file = base.resolve("config/appRelease.json");
		this.web = base.resolve("webroot").resolve(FOLDER);
		this.temp = base.resolve("local/temp").resolve(FOLDER);
	}

	/** 全部记录, 新发布的在前. */
	List<AppRelease> list() throws IOException {
		synchronized (LOCK) {
			if (!Files.isRegularFile(this.file)) {
				return new ArrayList<>();
			}
			AppRelease[] os = XGsonBuilder.instance().fromJson(Files.readString(this.file, StandardCharsets.UTF_8),
					AppRelease[].class);
			return os == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(os));
		}
	}

	/** 生效的记录中构建号最大的, 没有时返回 null. */
	static AppRelease latest(List<AppRelease> list, String platform) {
		return list.stream()
				.filter(o -> StringUtils.equals(o.getPlatform(), platform) && BooleanUtils.isTrue(o.getEnable()))
				.max(Comparator.comparing(AppRelease::getBuild)).orElse(null);
	}

	/** 保存上传的安装包, 返回临时文件的标识. */
	String upload(InputStream in) throws Exception {
		Files.createDirectories(this.temp);
		clean();
		String id = UUID.randomUUID().toString();
		Path path = this.temp.resolve(id);
		boolean done = false;
		try (OutputStream out = Files.newOutputStream(path)) {
			byte[] buffer = new byte[64 * 1024];
			long size = 0;
			int n;
			while ((n = in.read(buffer)) > 0) {
				size += n;
				if (size > MAX_SIZE) {
					throw new ExceptionAppRelease("安装包不能超过 1GB.");
				}
				out.write(buffer, 0, n);
			}
			done = true;
		} finally {
			if (!done) {
				Files.deleteIfExists(path);
			}
		}
		return id;
	}

	Path temp(String id) throws ExceptionAppRelease {
		// 标识由前端传回, 只能是上传时生成的格式, 不能包含路径
		if (!StringUtils.defaultString(id).matches("[0-9a-f-]{36}") || !Files.isRegularFile(this.temp.resolve(id))) {
			throw new ExceptionAppRelease("安装包已失效, 请重新上传.");
		}
		return this.temp.resolve(id);
	}

	void deleteTemp(String id) throws IOException {
		Files.deleteIfExists(this.temp.resolve(id));
	}

	/** 发布. uploadId 为空时使用记录中的外部地址. */
	void publish(AppRelease release, String uploadId) throws Exception {
		Path source = StringUtils.isEmpty(uploadId) ? null : temp(uploadId);
		if (source != null) {
			release.setSize(Files.size(source));
			release.setSha256(sha256(source));
		}
		synchronized (LOCK) {
			List<AppRelease> list = list();
			AppRelease latest = latest(list, release.getPlatform());
			if (latest != null && release.getBuild() <= latest.getBuild()) {
				throw new ExceptionAppRelease("构建号必须大于当前最新版本的 " + latest.getBuild() + ", 否则 App 检测不到更新.");
			}
			Path target = null;
			if (source != null) {
				String name = release.getPlatform() + "-" + release.getVersion() + "-" + release.getBuild() + ".apk";
				target = this.web.resolve(release.getId()).resolve(name);
				Files.createDirectories(target.getParent());
				Files.move(source, target);
				release.setDownloadUrl("/" + FOLDER + "/" + release.getId() + "/" + name);
			}
			list.add(0, release);
			try {
				save(list);
			} catch (IOException e) {
				if (target != null) {
					Files.move(target, source);
				}
				throw e;
			}
		}
	}

	/** 修改更新内容、自定义字段、是否强制更新, 下架或重新上架. 值为空时不修改. */
	AppRelease edit(String id, String notes, Map<String, String> custom, Boolean force, Boolean enable)
			throws Exception {
		synchronized (LOCK) {
			List<AppRelease> list = list();
			AppRelease release = list.stream().filter(o -> StringUtils.equals(o.getId(), id)).findFirst()
					.orElseThrow(() -> new ExceptionAppRelease("发布记录不存在."));
			if (notes != null) {
				release.setNotes(notes);
			}
			if (custom != null) {
				release.setCustom(custom);
			}
			if (force != null) {
				release.setForce(force);
			}
			if (enable != null) {
				release.setEnable(enable);
			}
			save(list);
			return release;
		}
	}

	/**
	 * 删除记录和它的安装包. App 正在获取的版本不能删除.
	 * <p>
	 * 先删除安装包再删除记录, 中途失败时记录还在, 可以重新删除, 不会留下找不到记录的安装包.
	 */
	AppRelease delete(String id) throws Exception {
		synchronized (LOCK) {
			List<AppRelease> list = list();
			AppRelease release = list.stream().filter(o -> StringUtils.equals(o.getId(), id)).findFirst()
					.orElseThrow(() -> new ExceptionAppRelease("发布记录不存在."));
			if (release == latest(list, release.getPlatform())) {
				throw new ExceptionAppRelease("当前最新的版本不能删除, 请先下架或发布新版本.");
			}
			// 只删除这个版本自己的目录
			Path folder = this.web.resolve(release.getId());
			if (release.getId().matches("[0-9a-f-]{36}") && Files.isDirectory(folder)) {
				List<Path> paths;
				try (Stream<Path> stream = Files.walk(folder)) {
					paths = stream.sorted(Comparator.reverseOrder()).collect(Collectors.toList());
				}
				for (Path path : paths) {
					Files.deleteIfExists(path);
				}
			}
			list.remove(release);
			save(list);
			return release;
		}
	}

	/** 先写临时文件再替换, 写到一半断电时不会丢失历史记录. */
	private void save(List<AppRelease> list) throws IOException {
		Files.createDirectories(this.file.getParent());
		Path path = this.file.resolveSibling(this.file.getFileName() + ".tmp");
		Files.writeString(path, XGsonBuilder.toJson(list), StandardCharsets.UTF_8);
		Files.move(path, this.file, StandardCopyOption.REPLACE_EXISTING);
	}

	private void clean() throws IOException {
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(this.temp)) {
			for (Path path : stream) {
				if (Files.getLastModifiedTime(path).toMillis() < System.currentTimeMillis() - TEMP_EXPIRE) {
					Files.deleteIfExists(path);
				}
			}
		}
	}

	private static String sha256(Path path) throws Exception {
		MessageDigest digest = MessageDigest.getInstance("SHA-256");
		try (InputStream in = new DigestInputStream(Files.newInputStream(path), digest)) {
			in.transferTo(OutputStream.nullOutputStream());
		}
		return Hex.encodeHexString(digest.digest());
	}

}

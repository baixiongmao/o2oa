package com.x.program.center.jaxrs.weblogo;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.io.IOUtils;

import com.x.base.core.project.config.Config;

/**
 * logo 文件的读写.
 * <p>
 * 每个 logo 写两份: servers/webServer 立即生效; config/coverToWebServer 会在每次启动时覆盖回 servers/webServer,
 * 所以重启和升级之后仍然有效. 二维码 logo 不经过 web 服务, 只有 config/bindLogo.png 一份.
 */
class LogoStore {

	private static final String LOGIN_DEFAULT = "o2_core/o2/xDesktop/$Authentication/default/icon/o2_logo.png";
	private static final String LOGIN_FLAT = "o2_core/o2/xDesktop/$Authentication/flat/icon/o2_logo.png";
	private static final String SKIN_ROOT = "o2_core/o2/xDesktop/$Default";
	private static final String DESKTOP_FILE = "logo_o2_40.png";
	private static final String WATERMARK_FILE = "pic_logo_sy.png";
	private static final String LOADING_FILE = "x_desktop/img/loading_home3.gif";
	private static final String FAVICON_FILE = "favicon.ico";

	private final Path web;
	private final Path cover;
	private final Path config;

	LogoStore() throws Exception {
		this(Paths.get(Config.base()));
	}

	LogoStore(Path base) {
		this.web = base.resolve(Config.DIR_SERVERS_WEBSERVER);
		this.cover = base.resolve(Config.DIR_CONFIG_COVERTOWEBSERVER);
		this.config = base.resolve(Config.DIR_CONFIG);
	}

	/** 当前是否使用了自定义 logo. */
	boolean customized(LogoType type) throws IOException {
		for (Path path : persistentPaths(type)) {
			if (Files.isRegularFile(path)) {
				return true;
			}
		}
		return false;
	}

	/** 当前正在使用的图片, 不存在返回 null. */
	byte[] read(LogoType type) throws Exception {
		if (type == LogoType.QRCODE) {
			Path path = this.config.resolve(bindLogoName());
			return Files.isRegularFile(path) ? Files.readAllBytes(path) : Config.bindLogo();
		}
		for (String file : webFiles(type)) {
			Path path = this.web.resolve(file);
			if (Files.isRegularFile(path)) {
				return Files.readAllBytes(path);
			}
		}
		return null;
	}

	void write(LogoType type, byte[] bytes) throws IOException {
		for (Path path : persistentPaths(type)) {
			write(path, bytes);
		}
		for (String file : webFiles(type)) {
			write(this.web.resolve(file), bytes);
		}
	}

	/** 删除自定义 logo, 恢复系统自带的图片. */
	void reset(LogoType type) throws IOException {
		for (Path path : persistentPaths(type)) {
			Files.deleteIfExists(path);
		}
		for (String file : webFiles(type)) {
			write(this.web.resolve(file), origin(type, file));
		}
	}

	private List<Path> persistentPaths(LogoType type) throws IOException {
		List<Path> list = new ArrayList<>();
		if (type == LogoType.QRCODE) {
			list.add(this.config.resolve(bindLogoName()));
			return list;
		}
		if (type == LogoType.FAVICON) {
			list.add(this.config.resolve(FAVICON_FILE));
		}
		for (String file : webFiles(type)) {
			list.add(this.cover.resolve(file));
		}
		return list;
	}

	/** logo 在 web 服务目录下的相对路径. */
	List<String> webFiles(LogoType type) throws IOException {
		switch (type) {
		case LOGIN:
			return List.of(LOGIN_DEFAULT, LOGIN_FLAT);
		case DESKTOP:
			return skinFiles(DESKTOP_FILE);
		case WATERMARK:
			return skinFiles(WATERMARK_FILE);
		case LOADING:
			return List.of(LOADING_FILE);
		case FAVICON:
			return List.of(FAVICON_FILE);
		default:
			return Collections.emptyList();
		}
	}

	/** 按实际存在的皮肤目录查找, 以后增加皮肤不用改代码. */
	private List<String> skinFiles(String name) throws IOException {
		List<String> list = new ArrayList<>();
		Path root = this.web.resolve(SKIN_ROOT);
		if (Files.isDirectory(root)) {
			try (DirectoryStream<Path> stream = Files.newDirectoryStream(root, Files::isDirectory)) {
				for (Path skin : stream) {
					if (Files.isRegularFile(skin.resolve("icons").resolve(name))) {
						list.add(SKIN_ROOT + "/" + skin.getFileName() + "/icons/" + name);
					}
				}
			}
		}
		Collections.sort(list);
		return list;
	}

	private static String bindLogoName() {
		return Paths.get(Config.PATH_CONFIG_BINDLOGO).getFileName().toString();
	}

	/** 系统自带图片随程序打包在 classpath 的 weblogo 目录下. */
	private static byte[] origin(LogoType type, String file) throws IOException {
		String name = Paths.get(file).getFileName().toString();
		if (type == LogoType.LOGIN) {
			name = LOGIN_FLAT.equals(file) ? "o2_logo_flat.png" : "o2_logo_default.png";
		}
		try (InputStream input = LogoStore.class.getClassLoader().getResourceAsStream("weblogo/" + name)) {
			if (input == null) {
				throw new IOException("default logo not found: " + name);
			}
			return IOUtils.toByteArray(input);
		}
	}

	/** 先写临时文件再替换, 避免用户读到写了一半的图片. */
	private static void write(Path path, byte[] bytes) throws IOException {
		Files.createDirectories(path.getParent());
		Path temp = path.resolveSibling(path.getFileName() + ".tmp");
		Files.write(temp, bytes);
		Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
	}

}

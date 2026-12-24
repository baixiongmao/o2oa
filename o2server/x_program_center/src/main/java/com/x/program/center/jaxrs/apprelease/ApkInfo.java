package com.x.program.center.jaxrs.apprelease;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 从 apk 的 AndroidManifest.xml (二进制格式) 中读取包名和版本.
 * <p>
 * 版本号写成资源引用等情况读不到, 对应的值为空, 由用户填写.
 */
class ApkInfo {

	private static final int CHUNK_XML = 0x0003;
	private static final int CHUNK_STRING_POOL = 0x0001;
	private static final int CHUNK_RESOURCE_MAP = 0x0180;
	private static final int CHUNK_START_ELEMENT = 0x0102;

	private static final int ATTR_VERSION_CODE = 0x0101021b;
	private static final int ATTR_VERSION_NAME = 0x0101021c;
	private static final int TYPE_STRING = 0x03;
	private static final int TYPE_INT_DEC = 0x10;
	private static final int TYPE_INT_HEX = 0x11;

	private static final int MAX_MANIFEST = 10 * 1024 * 1024;

	String packageName;
	String version;
	Long build;

	/** 不是 apk 文件时抛出异常. */
	static ApkInfo read(File file) throws ExceptionAppRelease {
		try (ZipFile zip = new ZipFile(file)) {
			ZipEntry entry = zip.getEntry("AndroidManifest.xml");
			if (entry == null) {
				throw new ExceptionAppRelease("这不是 APK 安装包. 如果是 AAB, 请先导出 APK.");
			}
			try (InputStream in = zip.getInputStream(entry)) {
				return parse(in.readNBytes(MAX_MANIFEST));
			}
		} catch (IOException e) {
			throw new ExceptionAppRelease("安装包已损坏或不是 APK 文件.");
		}
	}

	static ApkInfo parse(byte[] bytes) {
		ApkInfo info = new ApkInfo();
		try {
			info.parse(ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN));
		} catch (BufferUnderflowException | IndexOutOfBoundsException | IllegalArgumentException e) {
			// 格式不认识时当作没有读到
		}
		return info;
	}

	private void parse(ByteBuffer b) {
		if (b.getShort(0) != CHUNK_XML) {
			return;
		}
		int pos = b.getShort(2) & 0xffff;
		int pool = -1;
		int map = -1;
		while (pos + 8 <= b.limit()) {
			int type = b.getShort(pos) & 0xffff;
			int size = b.getInt(pos + 4);
			if (size < 8) {
				return;
			}
			if (type == CHUNK_STRING_POOL) {
				pool = pos;
			} else if (type == CHUNK_RESOURCE_MAP) {
				map = pos;
			} else if (type == CHUNK_START_ELEMENT) {
				// 第一个标签就是 manifest
				attributes(b, pos, pool, map);
				return;
			}
			pos += size;
		}
	}

	private void attributes(ByteBuffer b, int pos, int pool, int map) {
		int ext = pos + (b.getShort(pos + 2) & 0xffff);
		int start = ext + (b.getShort(ext + 8) & 0xffff);
		int size = b.getShort(ext + 10) & 0xffff;
		int count = b.getShort(ext + 12) & 0xffff;
		for (int i = 0; i < count; i++) {
			int at = start + i * size;
			int name = b.getInt(at + 4);
			int type = b.get(at + 15) & 0xff;
			int data = b.getInt(at + 16);
			int resource = resource(b, map, name);
			if (resource == ATTR_VERSION_CODE && (type == TYPE_INT_DEC || type == TYPE_INT_HEX)) {
				this.build = data & 0xffffffffL;
			} else if (resource == ATTR_VERSION_NAME && type == TYPE_STRING) {
				this.version = string(b, pool, data);
			} else if (resource == 0 && type == TYPE_STRING && "package".equals(string(b, pool, name))) {
				this.packageName = string(b, pool, data);
			}
		}
	}

	private static int resource(ByteBuffer b, int map, int name) {
		if (map < 0 || name < 0 || name >= (b.getInt(map + 4) - 8) / 4) {
			return 0;
		}
		return b.getInt(map + 8 + name * 4);
	}

	private static String string(ByteBuffer b, int pool, int index) {
		int header = b.getShort(pool + 2) & 0xffff;
		boolean utf8 = (b.getInt(pool + 16) & 0x100) != 0;
		int at = pool + b.getInt(pool + 20) + b.getInt(pool + header + index * 4);
		int length;
		if (utf8) {
			// 依次是字符数和字节数, 超过 127 时各占两个字节
			at += (b.get(at) & 0x80) != 0 ? 2 : 1;
			length = b.get(at++) & 0xff;
			if ((length & 0x80) != 0) {
				length = ((length & 0x7f) << 8) | (b.get(at++) & 0xff);
			}
		} else {
			length = b.getShort(at) & 0xffff;
			at += 2;
			if ((length & 0x8000) != 0) {
				length = ((length & 0x7fff) << 16) | (b.getShort(at) & 0xffff);
				at += 2;
			}
			length *= 2;
		}
		return new String(b.array(), at, length, utf8 ? StandardCharsets.UTF_8 : StandardCharsets.UTF_16LE);
	}

}

package com.x.program.center.jaxrs.weblogo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/**
 * 把上传的图片转换成各个位置需要的尺寸和格式.
 */
class LogoImages {

	static final int MAX_BYTES = 5 * 1024 * 1024;
	private static final int MAX_SIDE = 6000;
	/** 加载动画直接使用上传的 gif 时允许的最大边长 */
	private static final int MAX_LOADING_SIDE = 300;
	/** 加载动画每一帧 logo 的边长, 循环播放形成呼吸效果 */
	private static final int[] LOADING_FRAMES = { 76, 77, 79, 82, 85, 89, 92, 94, 96, 97, 98, 97, 96, 94, 92, 89, 85, 82,
			79, 77 };
	private static final int[] FAVICON_SIZES = { 16, 32, 48 };

	private final byte[] bytes;
	private final boolean gif;
	private final int width;
	private final int height;
	private final BufferedImage source;

	LogoImages(byte[] bytes) throws Exception {
		if (bytes == null || bytes.length == 0) {
			throw new ExceptionIllegalLogo("没有收到文件");
		}
		if (bytes.length > MAX_BYTES) {
			throw new ExceptionIllegalLogo("文件不能超过 5MB");
		}
		this.bytes = bytes;
		try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw new ExceptionIllegalLogo("只支持 png, jpg, gif 图片");
			}
			ImageReader reader = readers.next();
			try {
				String format = reader.getFormatName().toLowerCase();
				if (!"png".equals(format) && !"jpeg".equals(format) && !"jpg".equals(format)
						&& !"gif".equals(format)) {
					throw new ExceptionIllegalLogo("只支持 png, jpg, gif 图片");
				}
				this.gif = "gif".equals(format);
				reader.setInput(input);
				// 先看尺寸再解码, 避免超大图片占满内存
				this.width = reader.getWidth(0);
				this.height = reader.getHeight(0);
				if (this.width > MAX_SIDE || this.height > MAX_SIDE) {
					throw new ExceptionIllegalLogo("图片边长不能超过 " + MAX_SIDE + " 像素");
				}
				this.source = trim(reader.read(0));
			} catch (IOException | RuntimeException e) {
				throw new ExceptionIllegalLogo("图片无法读取, 请另存为 png 后重试");
			} finally {
				reader.dispose();
			}
		}
	}

	byte[] convert(LogoType type) throws Exception {
		switch (type) {
		case LOGIN:
			return png(fit(this.source, 36, 36, 36, 36, null));
		case DESKTOP:
			return png(fit(this.source, 40, 40, 40, 40, null));
		case WATERMARK:
			return png(watermark(fit(this.source, 260, 160, 500, 300, null)));
		case QRCODE:
			// 二维码按原始尺寸贴图, 必须是 64x64, 白底才能与二维码分开
			return png(fit(this.source, 54, 54, 64, 64, Color.WHITE));
		case LOADING:
			return loading();
		case FAVICON:
			return favicon();
		default:
			throw new ExceptionLogoNotExist(type.key());
		}
	}

	private byte[] loading() throws Exception {
		if (this.gif) {
			if (this.width > MAX_LOADING_SIDE || this.height > MAX_LOADING_SIDE) {
				throw new ExceptionIllegalLogo("加载动画的 gif 边长不能超过 " + MAX_LOADING_SIDE + " 像素");
			}
			return this.bytes;
		}
		return breath();
	}

	/** 用静态图片生成白底的呼吸动画, 页面背景本身是白色. */
	byte[] breath() throws Exception {
		List<BufferedImage> frames = new ArrayList<>();
		for (int size : LOADING_FRAMES) {
			frames.add(fit(this.source, size, size, 120, 120, Color.WHITE));
		}
		return animate(frames, 8);
	}

	/** 去掉四周的透明边, 统一为 ARGB. */
	private static BufferedImage trim(BufferedImage image) throws ExceptionIllegalLogo {
		int w = image.getWidth();
		int h = image.getHeight();
		BufferedImage argb = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
		draw(argb, image, 0, 0, w, h);
		int left = w;
		int top = h;
		int right = -1;
		int bottom = -1;
		int[] row = new int[w];
		for (int y = 0; y < h; y++) {
			argb.getRGB(0, y, w, 1, row, 0, w);
			for (int x = 0; x < w; x++) {
				if ((row[x] >>> 24) > 8) {
					left = Math.min(left, x);
					right = Math.max(right, x);
					top = Math.min(top, y);
					bottom = y;
				}
			}
		}
		if (right < 0) {
			throw new ExceptionIllegalLogo("图片是完全透明的");
		}
		return argb.getSubimage(left, top, right - left + 1, bottom - top + 1);
	}

	/** 等比缩放到 boxWidth x boxHeight 以内, 居中放到 width x height 的画布上. */
	private static BufferedImage fit(BufferedImage image, int boxWidth, int boxHeight, int width, int height,
			Color background) {
		double scale = Math.min((double) boxWidth / image.getWidth(), (double) boxHeight / image.getHeight());
		int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
		int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
		BufferedImage current = image;
		// 逐级减半, 大图直接缩到几十像素会有锯齿
		while (current.getWidth() >= w * 2 && current.getHeight() >= h * 2) {
			BufferedImage half = new BufferedImage(current.getWidth() / 2, current.getHeight() / 2,
					BufferedImage.TYPE_INT_ARGB_PRE);
			draw(half, current, 0, 0, half.getWidth(), half.getHeight());
			current = half;
		}
		BufferedImage canvas = new BufferedImage(width, height,
				background == null ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
		if (background != null) {
			Graphics2D g = canvas.createGraphics();
			g.setColor(background);
			g.fillRect(0, 0, width, height);
			g.dispose();
		}
		draw(canvas, current, (width - w) / 2, (height - h) / 2, w, h);
		return canvas;
	}

	private static void draw(BufferedImage target, BufferedImage image, int x, int y, int w, int h) {
		Graphics2D g = target.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(image, x, y, w, h, null);
		g.dispose();
	}

	/** 灰度, 12% 不透明度. */
	private static BufferedImage watermark(BufferedImage image) {
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int p = image.getRGB(x, y);
				int gray = (((p >> 16) & 0xff) * 299 + ((p >> 8) & 0xff) * 587 + (p & 0xff) * 114) / 1000;
				int alpha = Math.round((p >>> 24) * 0.12f);
				image.setRGB(x, y, (alpha << 24) | (gray << 16) | (gray << 8) | gray);
			}
		}
		return image;
	}

	private static byte[] png(BufferedImage image) throws IOException {
		try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			ImageIO.write(image, "png", out);
			return out.toByteArray();
		}
	}

	/** ico 文件: 6 字节文件头 + 每个尺寸 16 字节目录 + png 数据. */
	private byte[] favicon() throws IOException {
		List<byte[]> images = new ArrayList<>();
		int offset = 6 + 16 * FAVICON_SIZES.length;
		int total = offset;
		for (int size : FAVICON_SIZES) {
			byte[] image = png(fit(this.source, size, size, size, size, null));
			images.add(image);
			total += image.length;
		}
		ByteBuffer buffer = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
		buffer.putShort((short) 0).putShort((short) 1).putShort((short) FAVICON_SIZES.length);
		for (int i = 0; i < FAVICON_SIZES.length; i++) {
			buffer.put((byte) FAVICON_SIZES[i]).put((byte) FAVICON_SIZES[i]).put((byte) 0).put((byte) 0);
			buffer.putShort((short) 1).putShort((short) 32);
			buffer.putInt(images.get(i).length).putInt(offset);
			offset += images.get(i).length;
		}
		images.forEach(buffer::put);
		return buffer.array();
	}

	private static byte[] animate(List<BufferedImage> frames, int delay) throws IOException {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
		try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			try (ImageOutputStream output = ImageIO.createImageOutputStream(out)) {
				writer.setOutput(output);
				writer.prepareWriteSequence(null);
				for (BufferedImage frame : frames) {
					writer.writeToSequence(new IIOImage(frame, null, frameMetadata(writer, frame, delay)), null);
				}
				writer.endWriteSequence();
			}
			return out.toByteArray();
		} finally {
			writer.dispose();
		}
	}

	private static IIOMetadata frameMetadata(ImageWriter writer, BufferedImage frame, int delay) throws IOException {
		IIOMetadata metadata = writer.getDefaultImageMetadata(new ImageTypeSpecifier(frame),
				writer.getDefaultWriteParam());
		String format = metadata.getNativeMetadataFormatName();
		IIOMetadataNode root = new IIOMetadataNode(format);
		IIOMetadataNode control = new IIOMetadataNode("GraphicControlExtension");
		control.setAttribute("disposalMethod", "none");
		control.setAttribute("userInputFlag", "FALSE");
		control.setAttribute("transparentColorFlag", "FALSE");
		control.setAttribute("delayTime", Integer.toString(delay));
		control.setAttribute("transparentColorIndex", "0");
		root.appendChild(control);
		IIOMetadataNode extensions = new IIOMetadataNode("ApplicationExtensions");
		IIOMetadataNode loop = new IIOMetadataNode("ApplicationExtension");
		loop.setAttribute("applicationID", "NETSCAPE");
		loop.setAttribute("authenticationCode", "2.0");
		// 循环次数 0 表示一直播放
		loop.setUserObject(new byte[] { 1, 0, 0 });
		extensions.appendChild(loop);
		root.appendChild(extensions);
		metadata.mergeTree(format, root);
		return metadata;
	}

}

package com.calledshot.image;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Iterator;
import java.util.Locale;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import net.coobird.thumbnailator.Thumbnails;

import org.springframework.stereotype.Component;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/**
 * 올라온 이미지를 저장할 형태로 바꾼다.
 * 형식 확인 → 사진의 회전 정보(EXIF orientation) 반영 → 긴 변을 maxEdge 이하로 축소(확대는 안 함) → 다시 인코딩.
 * 원본 파일을 그대로 두지 않고 항상 새로 인코딩하므로 사진에 들어 있던 EXIF(촬영 위치 GPS 등)는 결과에 남지 않는다.
 */
@Component
public class ImageProcessor {

	/** 이보다 픽셀이 많으면 펼치기 전에 거절한다. 5천만 화소 사진 한 장을 펼쳐 줄이는 데 힙이 300~400MB 든다. */
	static final long MAX_PIXELS = 50_000_000L;

	private static final float JPEG_QUALITY = 0.85f;

	/** 한 번에 펼치는 이미지 수. 최악(5천만 화소) 두 장을 함께 펼치면 힙 700MB 로도 모자라서 한 장씩 한다. */
	private static final int MAX_CONCURRENT_DECODES = 1;

	private final DecodeLimiter decodeLimiter = new DecodeLimiter(MAX_CONCURRENT_DECODES, Duration.ofSeconds(10));

	private enum Format {
		JPEG, PNG, WEBP
	}

	private record Header(Format format, int width, int height) {
	}

	public ProcessedImage process(byte[] bytes, int maxEdge) {
		return process(bytes, maxEdge, 0);
	}

	/**
	 * thumbEdge 가 0 보다 크고 줄인 사진이 그보다 크면 긴 변을 thumbEdge 로 줄인 작은 사본도 만든다.
	 * 이미 펼친 사진에서 줄이므로 다시 펼치지 않는다.
	 */
	public ProcessedImage process(byte[] bytes, int maxEdge, int thumbEdge) {
		Header header = inspect(bytes);
		BufferedImage resized = decodeLimiter.run(
				() -> resize(bytes, Math.max(header.width(), header.height()) <= maxEdge, maxEdge));
		BufferedImage thumb = thumbEdge > 0 && Math.max(resized.getWidth(), resized.getHeight()) > thumbEdge
				? shrink(resized, thumbEdge) : null;
		// png는 투명 배경을 살리려고 png로 저장하고 나머지(jpg·webp)는 어느 브라우저에서나 보이는 jpg로 저장한다.
		if (header.format() == Format.PNG) {
			return new ProcessedImage(writePng(resized), "image/png", "png", resized.getWidth(), resized.getHeight(),
					thumb == null ? null : writePng(thumb));
		}
		return new ProcessedImage(writeJpeg(withoutAlpha(resized)), "image/jpeg", "jpg",
				resized.getWidth(), resized.getHeight(), thumb == null ? null : writeJpeg(withoutAlpha(thumb)));
	}

	private BufferedImage shrink(BufferedImage image, int edge) {
		try {
			return Thumbnails.of(image).size(edge, edge).asBufferedImage();
		}
		catch (IOException e) {
			throw new IllegalStateException("작은 사본 만들기 실패", e);
		}
	}

	/** 파일 머리말만 읽어 형식과 크기를 확인한다. 확장자나 Content-Type 은 보낸 쪽이 마음대로 정할 수 있어 믿지 않는다. */
	private Header inspect(byte[] bytes) {
		try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw new BusinessException(ErrorCode.UNSUPPORTED_IMAGE);
			}
			ImageReader reader = readers.next();
			try {
				Format format = formatOf(reader.getFormatName());
				reader.setInput(input);
				int width = reader.getWidth(0);
				int height = reader.getHeight(0);
				if ((long) width * height > MAX_PIXELS) {
					throw new BusinessException(ErrorCode.IMAGE_TOO_MANY_PIXELS);
				}
				return new Header(format, width, height);
			}
			finally {
				reader.dispose();
			}
		}
		catch (IOException e) {
			throw new BusinessException(ErrorCode.UNSUPPORTED_IMAGE);
		}
	}

	private Format formatOf(String formatName) {
		return switch (formatName.toLowerCase(Locale.ROOT)) {
			case "jpeg", "jpg" -> Format.JPEG;
			case "png" -> Format.PNG;
			case "webp" -> Format.WEBP;
			default -> throw new BusinessException(ErrorCode.UNSUPPORTED_IMAGE);
		};
	}

	private BufferedImage resize(byte[] bytes, boolean alreadySmall, int maxEdge) {
		try {
			Thumbnails.Builder<?> builder = Thumbnails.of(new ByteArrayInputStream(bytes)).useExifOrientation(true);
			return (alreadySmall ? builder.scale(1.0) : builder.size(maxEdge, maxEdge)).asBufferedImage();
		}
		catch (IOException | RuntimeException e) {
			// 머리말은 멀쩡하지만 내용이 깨진 파일
			throw new BusinessException(ErrorCode.UNSUPPORTED_IMAGE);
		}
	}

	/** jpg는 투명도를 담지 못하므로 투명한 부분을 흰 배경으로 채운다. */
	private BufferedImage withoutAlpha(BufferedImage image) {
		if (!image.getColorModel().hasAlpha()) {
			return image;
		}
		BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = rgb.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		g.drawImage(image, 0, 0, null);
		g.dispose();
		return rgb;
	}

	private byte[] writeJpeg(BufferedImage image) {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ImageOutputStream output = ImageIO.createImageOutputStream(out)) {
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionQuality(JPEG_QUALITY);
			writer.setOutput(output);
			writer.write(null, new IIOImage(image, null, null), param);
		}
		catch (IOException e) {
			throw new IllegalStateException("jpg 인코딩 실패", e);
		}
		finally {
			writer.dispose();
		}
		return out.toByteArray();
	}

	private byte[] writePng(BufferedImage image) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			ImageIO.write(image, "png", out);
		}
		catch (IOException e) {
			throw new IllegalStateException("png 인코딩 실패", e);
		}
		return out.toByteArray();
	}

}

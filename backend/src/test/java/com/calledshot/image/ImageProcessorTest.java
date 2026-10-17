package com.calledshot.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.junit.jupiter.api.Test;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

class ImageProcessorTest {

	// 1×1 무손실 WebP
	private static final String WEBP_1X1 = "UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==";

	private final ImageProcessor processor = new ImageProcessor();

	private static byte[] image(int width, int height, String format) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.ORANGE);
		g.fillRect(0, 0, width, height);
		g.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, format, out);
		return out.toByteArray();
	}

	/** 회전값(orientation)과 위치(GPS)가 든 EXIF를 붙인 jpg. */
	private static byte[] jpegWithExif(int width, int height, int orientation) throws Exception {
		TiffOutputSet exif = new TiffOutputSet();
		exif.getOrCreateRootDirectory().add(TiffTagConstants.TIFF_TAG_ORIENTATION, (short) orientation);
		exif.setGpsInDegrees(127.0, 37.5);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new ExifRewriter().updateExifMetadataLossless(image(width, height, "jpg"), out, exif);
		return out.toByteArray();
	}

	private static boolean hasExif(byte[] bytes) throws Exception {
		ImageMetadata metadata = Imaging.getMetadata(bytes);
		return metadata instanceof JpegImageMetadata jpeg && jpeg.getExif() != null;
	}

	/** 머리말(IHDR)만 있는 png. 픽셀을 읽기 전에 크기만으로 거절되는지 볼 때 쓴다. */
	private static byte[] pngHeaderOnly(int width, int height) {
		ByteBuffer ihdr = ByteBuffer.allocate(17)
				.put("IHDR".getBytes(StandardCharsets.US_ASCII))
				.putInt(width).putInt(height)
				.put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0);
		CRC32 crc = new CRC32();
		crc.update(ihdr.array());
		return ByteBuffer.allocate(8 + 4 + 17 + 4)
				.put(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})
				.putInt(13).put(ihdr.array()).putInt((int) crc.getValue())
				.array();
	}

	private static BufferedImage read(ProcessedImage processed) throws IOException {
		return ImageIO.read(new ByteArrayInputStream(processed.bytes()));
	}

	@Test
	void shrinksLongEdge() throws Exception {
		ProcessedImage result = processor.process(image(2000, 1000, "png"), 400);

		assertThat(result.width()).isEqualTo(400);
		assertThat(result.height()).isEqualTo(200);
		assertThat(result.contentType()).isEqualTo("image/png");
		assertThat(read(result).getWidth()).isEqualTo(400);
	}

	@Test
	void makesSmallCopyOnlyWhenLargerThanThumbEdge() throws Exception {
		ProcessedImage large = processor.process(image(2000, 1000, "jpg"), 1600, 320);
		ProcessedImage small = processor.process(image(200, 100, "jpg"), 1600, 320);

		BufferedImage thumb = ImageIO.read(new ByteArrayInputStream(large.thumbBytes()));
		assertThat(thumb.getWidth()).isEqualTo(320);
		assertThat(thumb.getHeight()).isEqualTo(160);
		assertThat(large.width()).isEqualTo(1600);
		assertThat(small.thumbBytes()).isNull();
	}

	@Test
	void doesNotUpscale() throws Exception {
		ProcessedImage result = processor.process(image(100, 50, "png"), 400);

		assertThat(result.width()).isEqualTo(100);
		assertThat(result.height()).isEqualTo(50);
	}

	@Test
	void appliesExifOrientation() throws Exception {
		// orientation 6 = 시계 방향 90° 회전해서 보여 줘야 하는 사진(세로로 찍은 휴대폰 사진에 흔하다)
		ProcessedImage result = processor.process(jpegWithExif(200, 100, 6), 400);

		assertThat(result.width()).isEqualTo(100);
		assertThat(result.height()).isEqualTo(200);
		assertThat(read(result).getHeight()).isEqualTo(200);
	}

	@Test
	void removesExifAndGps() throws Exception {
		byte[] original = jpegWithExif(200, 100, 1);
		assertThat(hasExif(original)).isTrue();

		ProcessedImage result = processor.process(original, 400);

		assertThat(result.contentType()).isEqualTo("image/jpeg");
		assertThat(hasExif(result.bytes())).isFalse();
	}

	@Test
	void readsWebp() throws Exception {
		ProcessedImage result = processor.process(Base64.getDecoder().decode(WEBP_1X1), 400);

		assertThat(result.contentType()).isEqualTo("image/jpeg");
		assertThat(result.extension()).isEqualTo("jpg");
		assertThat(read(result).getWidth()).isEqualTo(1);
	}

	@Test
	void rejectsNonImage() {
		assertThatThrownBy(() -> processor.process("hello".getBytes(StandardCharsets.UTF_8), 400))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.UNSUPPORTED_IMAGE);
	}

	@Test
	void rejectsGif() throws Exception {
		assertThatThrownBy(() -> processor.process(image(10, 10, "gif"), 400))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.UNSUPPORTED_IMAGE);
	}

	@Test
	void rejectsHugePixelCountBeforeDecoding() {
		// 파일은 작아도 펼치면 메모리를 수 GB 차지하는 이미지(압축 폭탄)를 픽셀을 읽기 전에 막는다.
		assertThatThrownBy(() -> processor.process(pngHeaderOnly(30_000, 30_000), 400))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.IMAGE_TOO_MANY_PIXELS);
	}

}

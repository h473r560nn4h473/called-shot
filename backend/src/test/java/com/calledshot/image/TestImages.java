package com.calledshot.image;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.springframework.mock.web.MockMultipartFile;

/** 업로드 테스트에서 쓰는 이미지와 저장 위치. */
public final class TestImages {

	/** 테스트 설정(app.upload.dir)과 같은 폴더 */
	public static final Path UPLOAD_DIR = Path.of("build/test-uploads");

	private TestImages() {
	}

	/** 테스트 설정(app.upload.private-dir)과 같은 폴더 */
	public static final Path PRIVATE_UPLOAD_DIR = Path.of("build/test-uploads-private");

	public static MockMultipartFile png(int width, int height) {
		return png("file", width, height);
	}

	/** multipart 파트 이름을 정한 png(예: receipt 나 photos) */
	public static MockMultipartFile png(String partName, int width, int height) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			ImageIO.write(image, "png", out);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return new MockMultipartFile(partName, "photo.png", "image/png", out.toByteArray());
	}

	/** 응답의 이미지 주소(/uploads/...)가 가리키는 실제 파일 */
	public static Path fileOf(String url) {
		return UPLOAD_DIR.resolve(url.substring("/uploads/".length()));
	}

}

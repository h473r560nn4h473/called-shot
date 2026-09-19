package com.calledshot.image;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * app.upload.dir: 공개 이미지 폴더(/uploads 로 누구나 볼 수 있음).
 * app.upload.private-dir: 비공개 이미지 폴더(영수증). 웹으로 직접 서빙하지 않는다.
 */
@ConfigurationProperties(prefix = "app.upload")
public record UploadProperties(String dir, String privateDir) {

	public Path root() {
		return Path.of(dir).toAbsolutePath().normalize();
	}

	public Path privateRoot() {
		return Path.of(privateDir).toAbsolutePath().normalize();
	}

}

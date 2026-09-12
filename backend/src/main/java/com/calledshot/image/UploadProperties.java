package com.calledshot.image;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** app.upload.dir: 업로드한 이미지를 저장하는 폴더 */
@ConfigurationProperties(prefix = "app.upload")
public record UploadProperties(String dir) {

	public Path root() {
		return Path.of(dir).toAbsolutePath().normalize();
	}

}

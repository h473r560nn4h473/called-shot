package com.calledshot.image;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

/**
 * 업로드 폴더에 파일을 쓰고 지운다. 경로는 폴더 기준 상대 경로(예: profile/파일명.jpg)로 주고받는다.
 * 파일 이름은 무작위로 새로 지어 올린 사람이 정한 이름이 경로에 끼어들 수 없게 한다.
 * 비공개 용도(영수증)는 공개 폴더와 다른 폴더에 둔다. 공개 폴더만 /uploads 로 서빙되므로 주소를 알아도 받을 수 없다.
 */
@Slf4j
@Component
public class ImageStorage {

	private final Path publicRoot;
	private final Path privateRoot;

	public ImageStorage(UploadProperties properties) {
		this.publicRoot = properties.root();
		this.privateRoot = properties.privateRoot();
		try {
			Files.createDirectories(publicRoot);
			Files.createDirectories(privateRoot);
		}
		catch (IOException e) {
			throw new UncheckedIOException("업로드 폴더를 만들 수 없습니다", e);
		}
	}

	public String save(ImagePurpose purpose, String extension, byte[] bytes) {
		String relativePath = purpose.getDirectory() + "/" + UUID.randomUUID() + "." + extension;
		Path target = resolve(purpose, relativePath);
		try {
			Files.createDirectories(target.getParent());
			Files.write(target, bytes);
		}
		catch (IOException e) {
			throw new UncheckedIOException("이미지를 저장할 수 없습니다", e);
		}
		return relativePath;
	}

	public byte[] read(ImagePurpose purpose, String relativePath) {
		try {
			return Files.readAllBytes(resolve(purpose, relativePath));
		}
		catch (IOException e) {
			throw new UncheckedIOException("이미지를 읽을 수 없습니다: " + relativePath, e);
		}
	}

	/** 파일이 이미 없거나 지우지 못해도 요청은 실패시키지 않는다(남은 파일은 기록만 남긴다). */
	public void delete(ImagePurpose purpose, String relativePath) {
		try {
			Files.deleteIfExists(resolve(purpose, relativePath));
		}
		catch (IOException e) {
			log.warn("이미지 파일 삭제 실패: {}", relativePath, e);
		}
	}

	private Path resolve(ImagePurpose purpose, String relativePath) {
		Path root = purpose.isPrivateFile() ? privateRoot : publicRoot;
		Path path = root.resolve(relativePath).normalize();
		if (!path.startsWith(root)) {
			throw new IllegalArgumentException("업로드 폴더 밖의 경로입니다: " + relativePath);
		}
		return path;
	}

}

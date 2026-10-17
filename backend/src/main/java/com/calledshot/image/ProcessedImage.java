package com.calledshot.image;

/** 저장할 준비가 끝난 이미지. extension 은 파일 확장자(jpg·png). thumbBytes 는 작은 사본(만들지 않았으면 null). */
public record ProcessedImage(byte[] bytes, String contentType, String extension, int width, int height,
		byte[] thumbBytes) {
}

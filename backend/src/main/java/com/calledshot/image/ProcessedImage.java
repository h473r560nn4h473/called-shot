package com.calledshot.image;

/** 저장할 준비가 끝난 이미지. extension 은 파일 확장자(jpg·png). */
public record ProcessedImage(byte[] bytes, String contentType, String extension, int width, int height) {
}

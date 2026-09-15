package com.calledshot.image;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 이미지를 어디에 쓰는지. 저장 폴더도 용도별로 나눈다. */
@Getter
@RequiredArgsConstructor
public enum ImagePurpose {

	PROFILE("profile"),
	REVIEW("review"),
	RECEIPT("receipt"),
	POST("post"),
	MENU_BOARD("menu");

	private final String directory;

}

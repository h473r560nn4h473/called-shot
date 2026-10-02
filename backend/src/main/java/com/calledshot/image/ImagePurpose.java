package com.calledshot.image;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 이미지를 어디에 쓰는지. 저장 폴더도 용도별로 나눈다.
 * 비공개(영수증·가게 제보 증거 사진)는 공개 업로드 폴더(/uploads 로 서빙)가 아닌 별도 폴더에 두고 관리자 API로만 내준다.
 */
@Getter
@RequiredArgsConstructor
public enum ImagePurpose {

	PROFILE("profile", false),
	REVIEW("review", false),
	RECEIPT("receipt", true),
	POST("post", false),
	MENU_BOARD("menu", false),
	STORE_EVIDENCE("store-report", true);

	private final String directory;
	private final boolean privateFile;

}

package com.calledshot.kakao;

/** 카카오 API 호출 실패(오류 응답·연결 실패·타임아웃). */
public class KakaoApiException extends RuntimeException {

	public KakaoApiException(String message, Throwable cause) {
		super(message, cause);
	}

}

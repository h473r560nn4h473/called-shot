package com.calledshot.publicdata;

/**
 * 공공데이터 API 호출 실패(오류 응답·연결 실패·타임아웃·해석할 수 없는 응답). 메시지에 인증키를 넣지 않는다.
 * retryable 이 false 면 다시 불러도 같은 결과다(인증키 거절이나 하루 사용 한도 넘음).
 */
public class PublicDataApiException extends RuntimeException {

	private final boolean retryable;

	public PublicDataApiException(String message, Throwable cause) {
		this(message, cause, true);
	}

	public PublicDataApiException(String message, Throwable cause, boolean retryable) {
		super(message, cause);
		this.retryable = retryable;
	}

	public boolean retryable() {
		return retryable;
	}

}

package com.calledshot.global.error;

import lombok.Getter;

/** 비즈니스 규칙 위반을 알리는 예외. GlobalExceptionHandler가 ErrorCode에 맞는 응답으로 바꾼다. */
@Getter
public class BusinessException extends RuntimeException {

	private final ErrorCode errorCode;

	public BusinessException(ErrorCode errorCode) {
		this(errorCode, errorCode.getMessage());
	}

	public BusinessException(ErrorCode errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}

}

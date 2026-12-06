package com.calledshot.global.error;

import java.util.List;

import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** 컨트롤러에서 올라온 예외를 공통 ErrorResponse로 바꾼다. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final String BINDING_FAILURE_MESSAGE = "형식이 올바르지 않습니다.";

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
		return respond(e.getErrorCode(), ErrorResponse.of(e.getErrorCode(), e.getMessage()));
	}

	/** 요청 본문·쿼리 객체 검증 실패. 값의 형식 자체가 틀린 경우(숫자 자리에 문자 등)는 공통 문구로 알려준다. */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleNotValid(MethodArgumentNotValidException e) {
		List<ErrorResponse.FieldError> fieldErrors = e.getBindingResult().getFieldErrors().stream()
				.map(error -> new ErrorResponse.FieldError(error.getField(),
						error.isBindingFailure() ? BINDING_FAILURE_MESSAGE : error.getDefaultMessage()))
				// 숫자가 아닌 값(NaN)은 최솟값과 최댓값 검사에 함께 걸려 같은 오류가 두 번 나온다
				.distinct()
				.toList();
		return respond(ErrorCode.INVALID_INPUT, ErrorResponse.of(ErrorCode.INVALID_INPUT, fieldErrors));
	}

	/** @RequestParam 등 메서드 파라미터에 직접 붙인 검증의 실패. */
	@ExceptionHandler(HandlerMethodValidationException.class)
	public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException e) {
		List<ErrorResponse.FieldError> fieldErrors = e.getParameterValidationResults().stream()
				.map(result -> new ErrorResponse.FieldError(result.getMethodParameter().getParameterName(),
						result.getResolvableErrors().getFirst().getDefaultMessage()))
				.toList();
		return respond(ErrorCode.INVALID_INPUT, ErrorResponse.of(ErrorCode.INVALID_INPUT, fieldErrors));
	}

	/** 형식이 틀린 값과 읽을 수 없는 본문. 올리다 끊기거나 깨진 multipart 본문도 보낸 쪽 문제다. */
	@ExceptionHandler({
			MethodArgumentTypeMismatchException.class,
			HttpMessageNotReadableException.class,
			MultipartException.class
	})
	public ResponseEntity<ErrorResponse> handleBadRequest(Exception e) {
		return respond(ErrorCode.INVALID_INPUT, ErrorResponse.of(ErrorCode.INVALID_INPUT));
	}

	/** 업로드 크기 제한(spring.servlet.multipart)을 넘은 요청. 컨트롤러에 닿기 전에 걸러진다. */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException e) {
		return respond(ErrorCode.IMAGE_TOO_LARGE, ErrorResponse.of(ErrorCode.IMAGE_TOO_LARGE));
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException e) {
		return respond(ErrorCode.NOT_FOUND, ErrorResponse.of(ErrorCode.NOT_FOUND));
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
		return respond(ErrorCode.METHOD_NOT_ALLOWED, ErrorResponse.of(ErrorCode.METHOD_NOT_ALLOWED));
	}

	/**
	 * 위에서 처리하지 않은 예외. 스프링 MVC 예외(415·406과 헤더·파라미터 누락 그리고 ResponseStatusException 등)는
	 * 자신이 가진 상태 코드를 유지하고 그 외만 500으로 기록한다.
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
		if (e instanceof org.springframework.web.ErrorResponse springError
				&& springError.getStatusCode().is4xxClientError()) {
			ErrorCode errorCode = ErrorCode.fromStatus(springError.getStatusCode());
			return ResponseEntity.status(springError.getStatusCode()).body(ErrorResponse.of(errorCode));
		}
		log.error("처리되지 않은 예외", e);
		return respond(ErrorCode.INTERNAL_ERROR, ErrorResponse.of(ErrorCode.INTERNAL_ERROR));
	}

	private ResponseEntity<ErrorResponse> respond(ErrorCode errorCode, ErrorResponse body) {
		return ResponseEntity.status(errorCode.getStatus()).body(body);
	}

}

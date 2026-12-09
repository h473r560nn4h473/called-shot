package com.calledshot.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/** API 에러 코드. 응답의 code 값은 상수 이름 그대로 나간다. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

	INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
	NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 콘텐츠 형식입니다."),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "점등이 필요합니다."),
	FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
	CONFLICT(HttpStatus.CONFLICT, "요청이 현재 상태와 맞지 않습니다."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),

	RESTAURANT_NOT_FOUND(HttpStatus.NOT_FOUND, "가게를 찾을 수 없습니다."),
	NO_RESTAURANT_IN_RADIUS(HttpStatus.NOT_FOUND, "반경 안에 음식점이 없습니다."),
	EXTERNAL_API_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지도 서비스에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요."),
	ADDRESS_NOT_FOUND(HttpStatus.BAD_REQUEST, "주소나 장소를 찾을 수 없습니다."),

	MENU_SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "품목 등록 신청을 찾을 수 없습니다."),
	MENU_SUBMISSION_NOT_PENDING(HttpStatus.CONFLICT, "이미 처리된 신청은 바꿀 수 없습니다."),
	MENU_SUBMISSION_NOT_APPROVED(HttpStatus.CONFLICT, "승인된 신청의 메뉴판 사진만 내릴 수 있습니다."),
	TOO_MANY_PENDING_SUBMISSIONS(HttpStatus.TOO_MANY_REQUESTS,
			"처리를 기다리는 품목 등록 신청이 너무 많습니다. 처리된 뒤 다시 신청해 주세요."),
	MENU_NOT_FOUND(HttpStatus.NOT_FOUND, "품목을 찾을 수 없습니다."),
	NO_MENUS_FOR_CONVENIENCE(HttpStatus.BAD_REQUEST, "편의점은 품목을 신청할 수 없습니다."),
	DUPLICATE_MENU(HttpStatus.CONFLICT, "같은 이름의 메뉴가 이미 있습니다."),
	REJECT_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "반려 사유를 입력해 주세요."),
	REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "후기를 찾을 수 없습니다."),
	RECEIPT_REQUIRED(HttpStatus.BAD_REQUEST, "영수증 사진을 첨부해 주세요."),
	TOO_MANY_PENDING_REVIEWS(HttpStatus.TOO_MANY_REQUESTS,
			"승인을 기다리는 후기가 너무 많습니다. 승인된 뒤 다시 써 주세요."),
	RECEIPT_NOT_FOUND(HttpStatus.NOT_FOUND, "영수증이 없습니다(처리 후 30일이 지나 삭제됐을 수 있습니다)."),
	REVIEW_NOT_PENDING(HttpStatus.CONFLICT, "이미 처리된 리뷰입니다."),
	REVIEW_CHANGED(HttpStatus.CONFLICT, "확인한 뒤에 리뷰가 수정됐습니다. 다시 확인해 주세요."),
	CANNOT_APPROVE_WITHOUT_RECEIPT(HttpStatus.CONFLICT, "영수증이 없는 리뷰는 승인할 수 없습니다."),
	CANNOT_VOTE_OWN(HttpStatus.BAD_REQUEST, "자신이 등록한 항목은 평가할 수 없습니다."),
	COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "답신을 찾을 수 없습니다."),
	TOO_MANY_REPLIES(HttpStatus.CONFLICT, "이 답신에는 더 답할 수 없습니다. 새 답신으로 이어 주세요."),
	POST_NOT_FOUND(HttpStatus.NOT_FOUND, "서신을 찾을 수 없습니다."),
	TOO_MANY_UPLOADS(HttpStatus.TOO_MANY_REQUESTS, "올린 이미지가 너무 많습니다. 서신을 저장하거나 내일 다시 시도해 주세요."),
	CANNOT_REPORT_OWN(HttpStatus.BAD_REQUEST, "자신이 등록한 항목은 신고할 수 없습니다."),
	ALREADY_REPORTED(HttpStatus.CONFLICT, "이미 신고한 대상입니다."),
	NOT_REPORTABLE(HttpStatus.BAD_REQUEST, "신고할 수 없는 대상입니다."),
	REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "처리할 신고가 없습니다."),
	NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다."),
	STORE_REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "가게 제보를 찾을 수 없습니다."),
	STORE_REPORT_NOT_PENDING(HttpStatus.CONFLICT, "이미 처리된 제보입니다."),
	TOO_MANY_PENDING_REPORTS(HttpStatus.TOO_MANY_REQUESTS,
			"처리를 기다리는 가게 제보가 너무 많습니다. 처리된 뒤 다시 제보해 주세요."),
	DUPLICATE_PENDING_REPORT(HttpStatus.CONFLICT, "이 가게에 처리를 기다리는 제보가 이미 있습니다."),
	EVIDENCE_REQUIRED(HttpStatus.BAD_REQUEST, "폐업 제보에는 증거 사진을 한 장 이상 첨부해 주세요."),
	TOO_MANY_EVIDENCE(HttpStatus.BAD_REQUEST, "증거 사진은 3장까지 첨부할 수 있습니다."),
	EVIDENCE_ONLY_FOR_CLOSURE(HttpStatus.BAD_REQUEST, "증거 사진은 폐업 제보에만 붙일 수 있습니다."),
	EVIDENCE_NOT_FOUND(HttpStatus.NOT_FOUND, "증거 사진이 없습니다(처리 후 30일이 지나 삭제됐을 수 있습니다)."),

	DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 전자우편입니다."),
	DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 별명입니다."),
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "전자우편 또는 비밀번호가 올바르지 않습니다."),
	ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "이용이 정지된 계정입니다."),
	INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 점등해 주세요."),
	PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "비밀번호가 올바르지 않습니다."),
	WITHDRAW_CONFIRMATION_MISMATCH(HttpStatus.BAD_REQUEST, "'소멸합니다'를 정확히 입력해 주세요."),
	INVALID_VERIFICATION_CODE(HttpStatus.BAD_REQUEST, "인증코드가 올바르지 않거나 만료되었습니다."),
	INVALID_VERIFICATION_TOKEN(HttpStatus.BAD_REQUEST, "전자우편 인증이 만료되었습니다. 다시 인증해 주세요."),
	VERIFICATION_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "지금 인증 요청이 많습니다. 잠시 후 다시 시도해 주세요."),

	UNSUPPORTED_SOCIAL_PROVIDER(HttpStatus.BAD_REQUEST, "지원하지 않는 외부 점등입니다."),
	SOCIAL_ACCOUNT_NOT_LINKED(HttpStatus.NOT_FOUND, "연동되지 않은 서비스입니다."),
	SOCIAL_ACCOUNT_IN_USE(HttpStatus.CONFLICT, "이미 다른 회원에 연결된 외부 계정입니다."),
	SOCIAL_PROVIDER_ALREADY_LINKED(HttpStatus.CONFLICT, "이미 연동된 서비스입니다. 해제한 뒤 다시 연동해 주세요."),
	LAST_LOGIN_METHOD(HttpStatus.CONFLICT, "마지막 남은 점등 수단은 해제할 수 없습니다."),
	USER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
	CANNOT_SUSPEND_ADMIN(HttpStatus.BAD_REQUEST, "관리자는 정지할 수 없습니다."),
	USER_NOT_SUSPENDED(HttpStatus.CONFLICT, "정지된 회원이 아닙니다."),
	ADMIN_SOCIAL_NOT_ALLOWED(HttpStatus.FORBIDDEN, "관리자 계정은 전자우편으로만 점등하며 외부 계정을 쓸 수 없습니다."),
	ADMIN_NOT_ALLOWED(HttpStatus.FORBIDDEN, "관리자 계정으로는 할 수 없습니다."),
	TERMS_NOT_AGREED(HttpStatus.FORBIDDEN, "약관에 동의해야 이용할 수 있습니다."),
	RESERVED_NICKNAME(HttpStatus.BAD_REQUEST, "'조율자'가 들어간 별명은 쓸 수 없습니다."),

	UNSUPPORTED_IMAGE(HttpStatus.BAD_REQUEST, "jpg, png, webp 이미지만 올릴 수 있습니다."),
	IMAGE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "이미지는 10MB 이하만 올릴 수 있습니다."),
	IMAGE_TOO_MANY_PIXELS(HttpStatus.BAD_REQUEST, "이미지 해상도가 너무 큽니다."),
	IMAGE_PROCESSING_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "지금 이미지를 처리하는 요청이 많습니다. 잠시 후 다시 시도해 주세요.");

	private final HttpStatus status;
	private final String message;

	/** 상태 코드에 맞는 에러 코드. 없으면 4xx는 INVALID_INPUT 이고 그 외는 INTERNAL_ERROR. */
	public static ErrorCode fromStatus(HttpStatusCode status) {
		for (ErrorCode code : values()) {
			if (code.status.value() == status.value()) {
				return code;
			}
		}
		return status.is4xxClientError() ? INVALID_INPUT : INTERNAL_ERROR;
	}

}

package com.calledshot.notification;

/**
 * COMMENT: 내 리뷰·글에 댓글. REPLY: 내 댓글에 답글. MENTION: 답글에서 나를 언급.
 * REVIEW_*: 리뷰 승인·반려. MENU_*: 메뉴 등록 신청 승인(일부라도)·반려. REPORT_*: 내 신고의 처리 결과.
 * STORE_REPORT_*: 내 가게 제보의 승인·반려.
 * ACCOUNT_SUSPENDED: 내 계정 정지.
 */
public enum NotificationType {
	COMMENT,
	REPLY,
	MENTION,
	REVIEW_APPROVED,
	REVIEW_REJECTED,
	MENU_APPROVED,
	MENU_REJECTED,
	REPORT_RESOLVED,
	REPORT_REJECTED,
	STORE_REPORT_APPROVED,
	STORE_REPORT_REJECTED,
	ACCOUNT_SUSPENDED
}

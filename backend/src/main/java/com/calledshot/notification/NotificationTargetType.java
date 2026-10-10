package com.calledshot.notification;

/** 알림을 눌렀을 때 갈 곳. 댓글 알림은 댓글이 달린 리뷰·글을 가리키고 메뉴 신청·가게 제보 결과는 신청·제보를 가리킨다. */
public enum NotificationTargetType {
	REVIEW("후기"),
	POST("서신"),
	COMMENT("답신"),
	MENU("메뉴"),
	MENU_SUBMISSION("품목 등록 신청"),
	STORE_REPORT("가게 제보"),
	ACCOUNT("계정");

	private final String label;

	NotificationTargetType(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

}

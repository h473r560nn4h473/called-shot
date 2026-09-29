package com.calledshot.moderation;

import java.time.LocalDateTime;

/**
 * 신고·관리 대상의 지금 상태. ownerId 는 작성자(메뉴는 등록 신청자이며 없으면 null)이고
 * preview 는 관리자 화면에 보여 줄 짧은 내용이고 open 은 누구나 볼 수 있는 상태인지
 * reportable 은 신고를 받는 대상인지(공개 상태여도 공지는 받지 않는다).
 */
public record ModeratedContent(Long id, Long ownerId, String preview, boolean open, boolean reportable,
		boolean hidden, boolean deleted, LocalDateTime createdAt) {

	private static final int PREVIEW_LENGTH = 100;

	public boolean isOwnedBy(Long userId) {
		return ownerId != null && ownerId.equals(userId);
	}

	/** 긴 내용은 앞부분만 남긴다. */
	public static String shorten(String text) {
		return text.length() <= PREVIEW_LENGTH ? text : text.substring(0, PREVIEW_LENGTH) + "…";
	}

}

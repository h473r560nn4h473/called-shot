package com.calledshot.report;

/**
 * 신고 대상의 지금 상태. ownerId 는 작성자(메뉴는 등록 신청자이며 없으면 null)이고
 * preview 는 관리자 화면에 보여 줄 짧은 내용이고 open 은 누구나 볼 수 있는 상태(신고할 수 있는 상태)인지.
 */
public record ReportedContent(Long id, Long ownerId, String preview, boolean open, boolean hidden, boolean deleted) {

	private static final int PREVIEW_LENGTH = 100;

	public boolean isOwnedBy(Long userId) {
		return ownerId != null && ownerId.equals(userId);
	}

	/** 긴 내용은 앞부분만 남긴다. */
	public static String shorten(String text) {
		return text.length() <= PREVIEW_LENGTH ? text : text.substring(0, PREVIEW_LENGTH) + "…";
	}

}

package com.calledshot.menu.submission.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 승인할 메뉴(신청 항목 id). 빠진 메뉴는 반려되며 반려가 있으면 사유가 필요하다. */
public record MenuSubmissionReviewRequest(
		@NotNull(message = "승인할 메뉴 목록이 필요합니다(모두 반려하려면 빈 목록).")
		List<@NotNull Long> approvedItemIds,

		@Size(max = 200, message = "반려 사유는 200자 이하로 입력해 주세요.")
		String rejectReason) {
}

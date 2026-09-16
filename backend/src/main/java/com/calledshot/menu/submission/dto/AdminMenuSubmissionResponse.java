package com.calledshot.menu.submission.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.menu.submission.MenuSubmission;

/** 관리자 처리 화면용. 신청 내용에 신청자 정보를 더한다. */
public record AdminMenuSubmissionResponse(
		Long id,
		Long restaurantId,
		String restaurantName,
		String photoUrl,
		ApprovalStatus status,
		String rejectReason,
		List<MenuSubmissionResponse.Item> items,
		LocalDateTime createdAt,
		Long submitterId,
		String submitterNickname) {

	public static AdminMenuSubmissionResponse of(MenuSubmission submission, String submitterNickname) {
		MenuSubmissionResponse base = MenuSubmissionResponse.from(submission);
		return new AdminMenuSubmissionResponse(base.id(), base.restaurantId(), base.restaurantName(), base.photoUrl(),
				base.status(), base.rejectReason(), base.items(), base.createdAt(), submission.getUserId(),
				submitterNickname);
	}

}

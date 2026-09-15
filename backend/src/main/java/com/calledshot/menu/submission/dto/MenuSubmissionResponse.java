package com.calledshot.menu.submission.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.menu.submission.MenuSubmission;
import com.calledshot.menu.submission.MenuSubmissionItem;

/** photoUrl 은 사진이 정리됐거나 관리자가 내렸으면 null. */
public record MenuSubmissionResponse(
		Long id,
		Long restaurantId,
		String restaurantName,
		String photoUrl,
		ApprovalStatus status,
		String rejectReason,
		List<Item> items,
		LocalDateTime createdAt) {

	public record Item(Long id, String name, Integer price, ApprovalStatus status) {

		static Item from(MenuSubmissionItem item) {
			return new Item(item.getId(), item.getName(), item.getPrice(), item.getStatus());
		}

	}

	public static MenuSubmissionResponse from(MenuSubmission submission) {
		return new MenuSubmissionResponse(
				submission.getId(),
				submission.getRestaurant().getId(),
				submission.getRestaurant().getName(),
				submission.getImage() == null ? null : submission.getImage().url(),
				submission.getStatus(),
				submission.getRejectReason(),
				submission.getItems().stream().map(Item::from).toList(),
				submission.getCreatedAt());
	}

}

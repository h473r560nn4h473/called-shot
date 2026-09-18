package com.calledshot.review.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.menu.Menu;
import com.calledshot.review.Review;
import com.calledshot.user.User;
import com.calledshot.user.UserStatus;

public record ReviewResponse(
		Long id,
		Long restaurantId,
		String restaurantName,
		int rating,
		String content,
		LocalDate visitDate,
		ApprovalStatus status,
		Author author,
		List<EatenMenu> menus,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {

	/** 탈퇴한 작성자는 누구인지 알 수 없게 id·사진 없이 "탈퇴한 회원"으로 보여 준다. */
	public record Author(Long id, String nickname, String profileImageUrl) {

		static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

		static Author from(User user) {
			if (user.getStatus() == UserStatus.WITHDRAWN) {
				return new Author(null, WITHDRAWN_NICKNAME, null);
			}
			String profileImageUrl = user.getProfileImage() == null ? null : user.getProfileImage().url();
			return new Author(user.getId(), user.getNickname(), profileImageUrl);
		}

	}

	/** 먹은 메뉴. 메뉴가 나중에 삭제돼도 이름은 그대로 보여 준다. */
	public record EatenMenu(Long id, String name) {

		static EatenMenu from(Menu menu) {
			return new EatenMenu(menu.getId(), menu.getName());
		}

	}

	public static ReviewResponse from(Review review) {
		return new ReviewResponse(
				review.getId(),
				review.getRestaurant().getId(),
				review.getRestaurant().getName(),
				review.getRating(),
				review.getContent(),
				review.getVisitDate(),
				review.getStatus(),
				Author.from(review.getAuthor()),
				review.getMenus().stream().map(EatenMenu::from).toList(),
				review.getCreatedAt(),
				review.getUpdatedAt());
	}

}

package com.calledshot.review.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.image.Image;
import com.calledshot.menu.Menu;
import com.calledshot.review.Review;
import com.calledshot.user.User;
import com.calledshot.user.UserStatus;
import com.calledshot.vote.VoteType;

/** rejectReason 은 반려됐을 때만 있다(작성자 본인의 내 리뷰 화면용). 영수증은 응답에 싣지 않는다. */
public record ReviewResponse(
		Long id,
		Long restaurantId,
		String restaurantName,
		int rating,
		String content,
		LocalDate visitDate,
		ApprovalStatus status,
		String rejectReason,
		Author author,
		List<EatenMenu> menus,
		List<Photo> photos,
		int upCount,
		int downCount,
		VoteType myVote,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {

	/** 탈퇴한 작성자는 누구인지 알 수 없게 id·사진 없이 "탈퇴한 회원"으로 보여 준다. */
	public record Author(Long id, String nickname, String profileImageUrl) {

		static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

		public static Author from(User user) {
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

	public record Photo(Long id, String url) {

		static Photo from(Image image) {
			return new Photo(image.getId(), image.url());
		}

	}

	/** photos 는 이 리뷰의 사진(보여 줄 순서대로)이고 myVote 는 보는 사람이 누른 표(없으면 null). */
	public static ReviewResponse of(Review review, List<Image> photos, VoteType myVote) {
		return new ReviewResponse(
				review.getId(),
				review.getRestaurant().getId(),
				review.getRestaurant().getName(),
				review.getRating(),
				review.getContent(),
				review.getVisitDate(),
				review.getStatus(),
				review.getRejectReason(),
				Author.from(review.getAuthor()),
				review.getMenus().stream().map(EatenMenu::from).toList(),
				photos.stream().map(Photo::from).toList(),
				review.getUpCount(),
				review.getDownCount(),
				myVote,
				review.getCreatedAt(),
				review.getUpdatedAt());
	}

}

package com.calledshot.review.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.image.Image;
import com.calledshot.menu.Menu;
import com.calledshot.review.Review;
import com.calledshot.user.dto.AuthorResponse;
import com.calledshot.vote.VoteType;

/**
 * rejectReason 은 반려됐을 때만 있다(작성자 본인의 내 리뷰 화면용). 영수증 파일은 응답에 싣지 않고
 * hasReceipt 로 영수증이 아직 남아 있는지만 알린다(처리 30일 뒤 지워지면 반려된 리뷰를 고칠 때 새로 올려야 한다).
 * hidden 은 신고로 숨겨진 리뷰(내 리뷰 목록에만 나온다).
 */
public record ReviewResponse(
		Long id,
		Long restaurantId,
		String restaurantName,
		int rating,
		String content,
		LocalDate visitDate,
		ApprovalStatus status,
		String rejectReason,
		boolean hidden,
		boolean hasReceipt,
		AuthorResponse author,
		List<EatenMenu> menus,
		List<Photo> photos,
		int upCount,
		int downCount,
		VoteType myVote,
		int commentCount,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {

	/** 먹은 메뉴. 메뉴가 나중에 삭제돼도 이름은 그대로 보여 주고 숨겨진 메뉴는 빼고 보여 준다. */
	public record EatenMenu(Long id, String name) {

		static EatenMenu from(Menu menu) {
			return new EatenMenu(menu.getId(), menu.getName());
		}

	}

	/** thumbUrl 은 작은 칸에 쓸 작은 사본 주소(없으면 url 과 같다). */
	public record Photo(Long id, String url, String thumbUrl) {

		static Photo from(Image image) {
			return new Photo(image.getId(), image.url(), image.thumbUrl());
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
				review.isHidden(),
				review.getReceipt() != null,
				AuthorResponse.from(review.getAuthor()),
				review.getMenus().stream().filter(menu -> !menu.isHidden()).map(EatenMenu::from).toList(),
				photos.stream().map(Photo::from).toList(),
				review.getUpCount(),
				review.getDownCount(),
				myVote,
				review.getCommentCount(),
				review.getCreatedAt(),
				review.getUpdatedAt());
	}

}

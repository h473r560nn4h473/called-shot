package com.calledshot.review.dto;

import com.calledshot.review.Review;

/** 관리자 처리 화면용. 리뷰 내용과 영수증을 받을 주소(관리자만 열 수 있고 지워졌으면 null). */
public record AdminReviewResponse(ReviewResponse review, String receiptUrl) {

	public static AdminReviewResponse of(Review review, ReviewResponse response) {
		String receiptUrl = review.getReceipt() == null ? null : "/api/admin/reviews/" + review.getId() + "/receipt";
		return new AdminReviewResponse(response, receiptUrl);
	}

}

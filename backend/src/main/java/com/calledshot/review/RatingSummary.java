package com.calledshot.review;

/** 공개 리뷰의 별점 평균(리뷰가 없으면 null)과 개수. 평균은 소수 첫째 자리까지 반올림한다. */
public record RatingSummary(Double average, long count) {

	public RatingSummary(Double average, Long count) {
		this(average == null ? null : Math.round(average * 10) / 10.0, count == null ? 0 : count);
	}

}

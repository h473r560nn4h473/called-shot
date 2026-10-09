package com.calledshot.review;

/**
 * 공개 리뷰의 별점 평균(리뷰가 없으면 null)과 개수. 평균은 소수 첫째 자리까지 반올림한다.
 * 조회 결과를 만들 때 어느 생성자를 쓰든 반올림되도록 기본 생성자에서 처리한다.
 */
public record RatingSummary(Double average, long count) {

	public RatingSummary {
		average = average == null ? null : Math.round(average * 10) / 10.0;
	}

	public RatingSummary(Double average, Long count) {
		this(average, count == null ? 0 : count);
	}

}

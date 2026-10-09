package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 조회 결과를 어느 생성자로 만들든(Hibernate 가 고르는 생성자는 환경마다 다를 수 있다) 평균은 반올림돼야 한다. */
class RatingSummaryTest {

	@Test
	void averageIsRoundedWithPrimitiveCount() {
		assertThat(new RatingSummary(Double.valueOf(13 / 3.0), 3L).average()).isEqualTo(4.3);
	}

	@Test
	void averageIsRoundedWithBoxedCount() {
		assertThat(new RatingSummary(Double.valueOf(13 / 3.0), Long.valueOf(3)).average()).isEqualTo(4.3);
	}

	@Test
	void noReviewsGivesNullAverageAndZeroCount() {
		RatingSummary summary = new RatingSummary(null, (Long) null);

		assertThat(summary.average()).isNull();
		assertThat(summary.count()).isZero();
	}

}

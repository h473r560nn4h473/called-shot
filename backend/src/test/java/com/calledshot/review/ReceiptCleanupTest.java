package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;

class ReceiptCleanupTest extends IntegrationTest {

	@Autowired
	ReviewReceiptCleaner cleaner;

	private long restaurantId;
	private String token;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private long review() throws Exception {
		return writtenReview(token, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
	}

	/** 관리자가 처리한 것처럼 상태와 처리 시각을 바꾼다. */
	private void processed(long reviewId, String status, LocalDateTime reviewedAt) {
		clearPersistenceContext();
		jdbc.update("UPDATE review SET status = ?, reviewed_at = ? WHERE id = ?", status, reviewedAt, reviewId);
	}

	private boolean hasReceipt(long reviewId) {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT receipt_image_id FROM review WHERE id = ?", Long.class, reviewId) != null;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	@Test
	void deletesReceiptsProcessedMoreThanThirtyDaysAgo() throws Exception {
		long approved = review();
		long rejected = review();
		processed(approved, "APPROVED", now().minusDays(31));
		processed(rejected, "REJECTED", now().minusDays(31));

		int deleted = cleaner.deleteExpired(now());

		assertThat(deleted).isEqualTo(2);
		assertThat(hasReceipt(approved)).isFalse();
		assertThat(hasReceipt(rejected)).isFalse();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'RECEIPT'", Integer.class)).isZero();
	}

	@Test
	void keepsPendingAndRecentlyProcessedReceipts() throws Exception {
		long pending = review();
		long recent = review();
		processed(recent, "APPROVED", now().minusDays(29));

		cleaner.deleteExpired(now());

		assertThat(hasReceipt(pending)).isTrue();
		assertThat(hasReceipt(recent)).isTrue();
	}

	@Test
	void myReviewsTellWhetherTheReceiptIsStillKept() throws Exception {
		long purged = review();
		long kept = review();
		processed(purged, "REJECTED", now().minusDays(31));
		cleaner.deleteExpired(now());

		mockMvc.perform(get("/api/users/me/reviews").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(jsonPath("$.content[?(@.id == %d)].hasReceipt".formatted(purged)).value(false))
				.andExpect(jsonPath("$.content[?(@.id == %d)].hasReceipt".formatted(kept)).value(true));
	}

	@Test
	void rejectedReviewWithoutReceiptNeedsNewOneToResubmit() throws Exception {
		long id = review();
		processed(id, "REJECTED", now().minusDays(31));
		cleaner.deleteExpired(now());

		editReview(token, id, reviewJson(4, "다시 냄", today(), "[]"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("RECEIPT_REQUIRED"));
		editReview(token, id, reviewJson(4, "다시 냄", today(), "[]"), TestImages.png("receipt", 10, 10))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"));
	}

}

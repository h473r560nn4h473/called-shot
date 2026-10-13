package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;

class ReviewApprovalTest extends IntegrationTest {

	private long restaurantId;
	private String memberToken;
	private long adminId;
	private String adminToken;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		adminId = signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
	}

	private long pendingReview(String content) throws Exception {
		return writtenReview(memberToken, restaurantId, reviewJson(5, content, today(), "[]"));
	}

	/** 관리자가 화면에서 본 리뷰의 수정 시각(대기열 응답의 updatedAt 과 같은 값) */
	private String seenVersion(long reviewId) {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", LocalDateTime.class, reviewId)
				.toString();
	}

	private ResultActions approve(String token, long reviewId) throws Exception {
		return approve(token, reviewId, seenVersion(reviewId));
	}

	private ResultActions approve(String token, long reviewId, String seenVersion) throws Exception {
		return mockMvc.perform(post("/api/admin/reviews/{id}/approve", reviewId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"updatedAt\": \"%s\"}".formatted(seenVersion)));
	}

	private ResultActions reject(String token, long reviewId, String reason) throws Exception {
		return mockMvc.perform(post("/api/admin/reviews/{id}/reject", reviewId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"%s\", \"updatedAt\": \"%s\"}".formatted(reason, seenVersion(reviewId))));
	}

	@Test
	void approvingVersionChangedSinceViewedIs409() throws Exception {
		long id = pendingReview("처음 내용");
		String seen = seenVersion(id);
		clock.advance(Duration.ofSeconds(1));
		editReview(memberToken, id, reviewJson(5, "몰래 고친 내용", today(), "[]"), TestImages.png("receipt", 10, 10));

		approve(adminToken, id, seen)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("REVIEW_CHANGED"));
	}

	@Test
	void reviewWithoutReceiptCannotBeApproved() throws Exception {
		long id = pendingReview("맛있어요");
		clearPersistenceContext();
		jdbc.update("UPDATE review SET receipt_image_id = NULL WHERE id = ?", id);

		approve(adminToken, id)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CANNOT_APPROVE_WITHOUT_RECEIPT"));
	}

	@Test
	void approvedReviewBecomesPublic() throws Exception {
		long id = pendingReview("맛있어요");

		approve(adminToken, id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"));

		clearPersistenceContext();
		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId))
				.andExpect(jsonPath("$.content[0].id").value(id));
		assertThat(jdbc.queryForObject("SELECT reviewed_by FROM review WHERE id = ?", Long.class, id)).isEqualTo(adminId);
	}

	@Test
	void rejectNeedsReasonAndShowsItToAuthor() throws Exception {
		long id = pendingReview("맛있어요");

		reject(adminToken, id, " ").andExpect(status().isBadRequest());
		reject(adminToken, id, "영수증의 가게 이름이 다릅니다")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));

		clearPersistenceContext();
		mockMvc.perform(get("/api/users/me/reviews").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(jsonPath("$.content[0].status").value("REJECTED"))
				.andExpect(jsonPath("$.content[0].rejectReason").value("영수증의 가게 이름이 다릅니다"));
	}

	@Test
	void processedReviewCannotBeProcessedAgain() throws Exception {
		long id = pendingReview("맛있어요");
		approve(adminToken, id);

		approve(adminToken, id)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("REVIEW_NOT_PENDING"));
		reject(adminToken, id, "늦은 반려").andExpect(status().isConflict());
	}

	@Test
	void receiptIsDownloadableByAdminOnly() throws Exception {
		long id = pendingReview("맛있어요");
		clearPersistenceContext();

		mockMvc.perform(get("/api/admin/reviews/{id}/receipt", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
		mockMvc.perform(get("/api/admin/reviews/{id}/receipt", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/reviews/{id}/receipt", id)).andExpect(status().isUnauthorized());
	}

	@Test
	void membersCannotApprove() throws Exception {
		long id = pendingReview("맛있어요");

		approve(memberToken, id).andExpect(status().isForbidden());
	}

	@Test
	void queueShowsPendingOldestFirstWithReceiptLink() throws Exception {
		long first = pendingReview("첫째");
		long second = pendingReview("둘째");
		approve(adminToken, pendingReview("처리됨"));
		clearPersistenceContext();

		mockMvc.perform(get("/api/admin/reviews").param("status", "PENDING")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].review.id").value(first))
				.andExpect(jsonPath("$.content[1].review.id").value(second))
				.andExpect(jsonPath("$.content[0].review.author.nickname").value("별지기"))
				.andExpect(jsonPath("$.content[0].receiptUrl").value("/api/admin/reviews/" + first + "/receipt"));
	}

	@Test
	void deletedReviewIs404() throws Exception {
		long id = pendingReview("맛있어요");
		mockMvc.perform(delete("/api/reviews/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken));

		approve(adminToken, id).andExpect(status().isNotFound());
	}

}

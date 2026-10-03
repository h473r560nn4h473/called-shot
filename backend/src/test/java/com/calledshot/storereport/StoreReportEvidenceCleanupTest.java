package com.calledshot.storereport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class StoreReportEvidenceCleanupTest extends IntegrationTest {

	@Autowired
	StoreReportEvidenceCleaner cleaner;

	private String token;
	private LocalDateTime now;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별빛");
		token = accessTokenFor("me@calledshot.test");
		now = LocalDateTime.now(clock);
	}

	/** 사진 두 장을 붙인 폐업 제보를 내고 처리 상태와 처리 시각을 정해 둔다. */
	private long closure(String status, LocalDateTime reviewedAt) throws Exception {
		long restaurantId = insertRestaurant("c-" + System.nanoTime(), "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663,
				126.9779);
		String body = mockMvc.perform(multipart("/api/store-reports")
						.file(jsonPart("{\"type\": \"CLOSURE\", \"restaurantId\": %d}".formatted(restaurantId)))
						.file(TestImages.png("evidence", 10, 10))
						.file(TestImages.png("evidence", 10, 10))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();
		clearPersistenceContext();
		jdbc.update("UPDATE store_report SET status = ?, reviewed_at = ? WHERE id = ?", status,
				reviewedAt == null ? null : Timestamp.valueOf(reviewedAt), id);
		return id;
	}

	private int evidenceOf(long reportId) {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'STORE_EVIDENCE' AND target_id = ?",
				Integer.class, reportId);
	}

	@Test
	void evidenceIsDeleted30DaysAfterReview() throws Exception {
		long old = closure("APPROVED", now.minusDays(31));
		long oldRejected = closure("REJECTED", now.minusDays(40));
		long recent = closure("REJECTED", now.minusDays(29));
		long pending = closure("PENDING", null);

		assertThat(cleaner.deleteExpired(now)).isEqualTo(4);

		assertThat(evidenceOf(old)).isZero();
		assertThat(evidenceOf(oldRejected)).isZero();
		assertThat(evidenceOf(recent)).isEqualTo(2);
		assertThat(evidenceOf(pending)).isEqualTo(2);
	}

	@Test
	void runningTwiceIsSafe() throws Exception {
		closure("APPROVED", now.minusDays(31));

		assertThat(cleaner.deleteExpired(now)).isEqualTo(2);
		clearPersistenceContext();
		assertThat(cleaner.deleteExpired(now)).isZero();
	}

}

package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class ReviewReceiptTest extends IntegrationTest {

	private long restaurantId;
	private String token;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private String json() {
		return reviewJson(5, "맛있어요", today(), "[]");
	}

	private String editJson(List<Long> keepPhotoIds) {
		return "{\"rating\": 4, \"content\": \"고침\", \"visitDate\": \"%s\", \"keepPhotoIds\": %s}"
				.formatted(today(), keepPhotoIds);
	}

	private static MockMultipartFile photo() {
		return TestImages.png("photos", 20, 20);
	}

	private String receiptPath(long reviewId) {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT i.stored_path FROM review r JOIN image i ON i.id = r.receipt_image_id"
				+ " WHERE r.id = ?", String.class, reviewId);
	}

	private List<Long> photoIds(long reviewId) {
		clearPersistenceContext();
		return jdbc.queryForList("SELECT id FROM image WHERE purpose = 'REVIEW' AND target_id = ? ORDER BY sort_order",
				Long.class, reviewId);
	}

	@Test
	void newReviewWaitsForApprovalAndIsNotPublic() throws Exception {
		writeReview(token, restaurantId, json())
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDING"));

		clearPersistenceContext();
		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId))
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void receiptIsRequired() throws Exception {
		mockMvc.perform(multipart("/api/restaurants/{id}/reviews", restaurantId)
						.file(jsonPart(json()))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest());
	}

	@Test
	void receiptIsStoredPrivatelyAndNeverServed() throws Exception {
		String body = writeReview(token, restaurantId, json()).andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();
		String path = receiptPath(id);

		assertThat(body).doesNotContain(path);
		assertThat(Files.exists(TestImages.PRIVATE_UPLOAD_DIR.resolve(path))).isTrue();
		assertThat(Files.exists(TestImages.UPLOAD_DIR.resolve(path))).isFalse();
		mockMvc.perform(get("/uploads/" + path)).andExpect(status().isNotFound());
	}

	@Test
	void photosUpToFiveAreShownInOrder() throws Exception {
		writeReview(token, restaurantId, json(), photo(), photo(), photo(), photo(), photo())
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.photos.length()").value(5))
				.andExpect(jsonPath("$.photos[0].url").value(startsWith("/uploads/review/")));
	}

	@Test
	void largePhotoGetsSmallCopyForTheList() throws Exception {
		String body = writeReview(token, restaurantId, json(), TestImages.png("photos", 800, 600), photo())
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String url = JsonPath.read(body, "$.photos[0].url");
		String thumbUrl = JsonPath.read(body, "$.photos[0].thumbUrl");

		assertThat(thumbUrl).startsWith("/uploads/review/").isNotEqualTo(url);
		assertThat(Files.exists(TestImages.fileOf(thumbUrl))).isTrue();
		// 이미 작은 사진은 사본 없이 원본 주소를 그대로 쓴다
		assertThat((String) JsonPath.read(body, "$.photos[1].thumbUrl")).isEqualTo(JsonPath.read(body, "$.photos[1].url"));
	}

	@Test
	void sixPhotosIs400() throws Exception {
		writeReview(token, restaurantId, json(), photo(), photo(), photo(), photo(), photo(), photo())
				.andExpect(status().isBadRequest());
	}

	@Test
	void editKeepsChosenPhotosAndAddsNew() throws Exception {
		String body = writeReview(token, restaurantId, json(), photo(), photo()).andReturn().getResponse()
				.getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();
		List<Long> before = photoIds(id);

		editReview(token, id, editJson(List.of(before.get(1))), photo())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.photos.length()").value(2))
				.andExpect(jsonPath("$.photos[0].id").value(before.get(1)));

		clearPersistenceContext();
		assertThat(photoIds(id)).hasSize(2).doesNotContain(before.get(0));
	}

	@Test
	void editCannotExceedFivePhotos() throws Exception {
		String body = writeReview(token, restaurantId, json(), photo(), photo(), photo(), photo()).andReturn()
				.getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();

		editReview(token, id, editJson(photoIds(id)), photo(), photo()).andExpect(status().isBadRequest());
	}

	@Test
	void keepingSomeoneElsesPhotoIs400() throws Exception {
		String body = writeReview(token, restaurantId, json(), photo()).andReturn().getResponse().getContentAsString();
		long first = ((Number) JsonPath.read(body, "$.id")).longValue();
		long second = writtenReview(token, restaurantId, json());

		editReview(token, second, editJson(photoIds(first))).andExpect(status().isBadRequest());
	}

	@Test
	void rejectedReviewEditedGoesBackToPending() throws Exception {
		long id = writtenReview(token, restaurantId, json());
		jdbc.update("UPDATE review SET status = 'REJECTED', reject_reason = '영수증이 흐림' WHERE id = ?", id);
		clearPersistenceContext();

		editReview(token, id, editJson(List.of()), TestImages.png("receipt", 10, 10))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.rejectReason").doesNotExist());
	}

	@Test
	void approvedReviewEditStaysApproved() throws Exception {
		long id = writtenReview(token, restaurantId, json());
		approveReview(id);

		editReview(token, id, editJson(List.of()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.content").value("고침"));
	}

	@Test
	void deletingReviewRemovesReceiptAndPhotos() throws Exception {
		String body = writeReview(token, restaurantId, json(), photo()).andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();

		mockMvc.perform(delete("/api/reviews/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNoContent());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT receipt_image_id FROM review WHERE id = ?", Long.class, id)).isNull();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose IN ('RECEIPT', 'REVIEW')",
				Integer.class)).isZero();
	}

}

package com.calledshot.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/**
 * 사진을 펼치는 동안(처리 자리를 기다리는 시간 포함) DB 연결을 잡고 있으면 사진이 몰릴 때 연결이 바닥나
 * 다른 요청까지 멈춘다. 그래서 사진을 올리는 모든 곳에서 사진 처리가 트랜잭션 밖에서 도는지 실제로 커밋하며 확인한다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ImageOutsideTransactionTest extends IntegrationTest {

	@MockitoSpyBean
	ImageProcessor imageProcessor;

	/** 사진을 처리할 때마다 그 순간 트랜잭션이 열려 있었는지 */
	private final List<Boolean> inTransaction = new ArrayList<>();

	private String token;
	private long restaurantId;

	@BeforeEach
	void setUp() throws Exception {
		doAnswer(invocation -> {
			inTransaction.add(TransactionSynchronizationManager.isActualTransactionActive());
			return invocation.callRealMethod();
		}).when(imageProcessor).process(any(), anyInt(), anyInt());
		signUp("photo@calledshot.test", "사진가");
		token = accessTokenFor("photo@calledshot.test");
		restaurantId = insertRestaurant("outside-tx", "별 국밥", "음식 > 한식", 37.5, 127.0);
	}

	@AfterEach
	void cleanUp() {
		truncateAllTables();
	}

	@Test
	void profileImage() throws Exception {
		mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/profile-image")
				.file(TestImages.png(20, 20))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk());

		assertThat(inTransaction).containsExactly(false);
	}

	@Test
	void postImage() throws Exception {
		mockMvc.perform(multipart("/api/posts/images")
				.file(TestImages.png(20, 20))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isCreated());

		assertThat(inTransaction).containsExactly(false);
	}

	@Test
	void reviewWriteAndEdit() throws Exception {
		long reviewId = ((Number) JsonPath.read(
				writeReview(token, restaurantId, reviewJson(5, "맛있어요", today(), "[]"), TestImages.png("photos", 20, 20))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id")).longValue();
		editReview(token, reviewId, reviewJson(4, "다시 와도 맛있어요", today(), "[]"),
				TestImages.png("receipt", 10, 10), TestImages.png("photos", 20, 20))
				.andExpect(status().isOk());

		// 쓰기: 영수증과 사진 하나. 고치기: 새 영수증과 새 사진 하나.
		assertThat(inTransaction).containsExactly(false, false, false, false);
	}

	@Test
	void menuSubmission() throws Exception {
		submitMenus(token, restaurantId, "[{\"name\": \"순대국밥\", \"price\": 9000}]")
				.andExpect(status().isCreated());

		assertThat(inTransaction).containsExactly(false);
	}

	@Test
	void storeReportEvidence() throws Exception {
		mockMvc.perform(multipart("/api/store-reports")
				.file(jsonPart("{\"type\": \"CLOSURE\", \"restaurantId\": %d}".formatted(restaurantId)))
				.file(TestImages.png("evidence", 20, 20))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isCreated());

		assertThat(inTransaction).containsExactly(false);
	}

	/** 작은 사본도 원본과 함께 저장되고 후기를 지우면 함께 지워진다(파일은 커밋한 뒤에 지운다). */
	@Test
	void smallCopyIsDeletedWithThePhoto() throws Exception {
		String body = writeReview(token, restaurantId, reviewJson(5, "맛있어요", today(), "[]"),
				TestImages.png("photos", 800, 600))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long reviewId = ((Number) JsonPath.read(body, "$.id")).longValue();
		Path photo = TestImages.fileOf(JsonPath.read(body, "$.photos[0].url"));
		Path thumb = TestImages.fileOf(JsonPath.read(body, "$.photos[0].thumbUrl"));
		assertThat(photo).exists();
		assertThat(thumb).exists();

		mockMvc.perform(delete("/api/reviews/{id}", reviewId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNoContent());

		assertThat(photo).doesNotExist();
		assertThat(thumb).doesNotExist();
	}

	/** 한도를 넘은 요청은 지금처럼 사진을 펼치기 전에 거절한다. */
	@Test
	void rejectedRequestDoesNotTouchPhotos() throws Exception {
		writeReview(token, 999_999L, reviewJson(5, "없는 가게", today(), "[]"))
				.andExpect(status().isNotFound());

		assertThat(inTransaction).isEmpty();
	}

}

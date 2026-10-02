package com.calledshot.storereport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.image.TestImages;
import com.calledshot.location.GeocodeService;
import com.calledshot.location.dto.GeocodeResponse;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class StoreReportTest extends IntegrationTest {

	@MockitoBean
	GeocodeService geocodeService;

	private String token;
	private long restaurantId;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별빛");
		token = accessTokenFor("me@calledshot.test");
		restaurantId = insertRestaurant("8001", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779);
		when(geocodeService.geocode(anyString())).thenReturn(new GeocodeResponse(37.5180, 126.8947, "문래동"));
	}

	private static MockMultipartFile evidence() {
		return TestImages.png("evidence", 10, 10);
	}

	private ResultActions report(String accessToken, String json, MockMultipartFile... files) throws Exception {
		var request = multipart("/api/store-reports").file(jsonPart(json));
		for (MockMultipartFile file : files) {
			request.file(file);
		}
		if (accessToken != null) {
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
		}
		return mockMvc.perform(request);
	}

	private String closure() {
		return "{\"type\": \"CLOSURE\", \"restaurantId\": %d, \"description\": \"간판이 내려갔어요\"}".formatted(restaurantId);
	}

	private static String newStore(String name) {
		return "{\"type\": \"NEW\", \"name\": \"%s\", \"foodGroup\": \"SNACK\", \"address\": \"서울 영등포구 문래로 1\"}"
				.formatted(name);
	}

	private long reportedId(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	@Test
	void newStoreIsSavedWithGeocodedPoint() throws Exception {
		long id = reportedId(report(token, newStore("새 분식"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.type").value("NEW"))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.name").value("새 분식"))
				.andExpect(jsonPath("$.foodGroup").value("SNACK"))
				.andExpect(jsonPath("$.evidenceCount").value(0)));

		assertThat(jdbc.queryForMap("SELECT lat, lng, address FROM store_report WHERE id = ?", id))
				.containsEntry("address", "서울 영등포구 문래로 1");
		assertThat(jdbc.queryForObject("SELECT lat FROM store_report WHERE id = ?", Double.class, id)).isEqualTo(37.518);
	}

	@Test
	void newStoreNeedsNameGroupAndAddress() throws Exception {
		report(token, "{\"type\": \"NEW\", \"foodGroup\": \"SNACK\", \"address\": \"서울\"}")
				.andExpect(status().isBadRequest());
		report(token, "{\"type\": \"NEW\", \"name\": \"새 분식\", \"address\": \"서울\"}")
				.andExpect(status().isBadRequest());
		report(token, "{\"type\": \"NEW\", \"name\": \"새 분식\", \"foodGroup\": \"SNACK\"}")
				.andExpect(status().isBadRequest());
	}

	@Test
	void unknownAddressIs400() throws Exception {
		when(geocodeService.geocode(anyString())).thenThrow(new BusinessException(ErrorCode.ADDRESS_NOT_FOUND));

		report(token, newStore("새 분식"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"));
	}

	@Test
	void closureNeedsOneToThreePhotos() throws Exception {
		report(token, closure())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("EVIDENCE_REQUIRED"));
		report(token, closure(), evidence(), evidence(), evidence(), evidence())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("TOO_MANY_EVIDENCE"));

		report(token, closure(), evidence())
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.restaurantId").value(restaurantId))
				.andExpect(jsonPath("$.restaurantName").value("국밥집"))
				.andExpect(jsonPath("$.description").value("간판이 내려갔어요"))
				.andExpect(jsonPath("$.evidenceCount").value(1));
	}

	@Test
	void closureOfHiddenOrUnknownRestaurantIs404() throws Exception {
		long hidden = insertRestaurant("8002", "숨긴 집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779, true);

		report(token, "{\"type\": \"CLOSURE\", \"restaurantId\": %d}".formatted(hidden), evidence())
				.andExpect(status().isNotFound());
		report(token, "{\"type\": \"CLOSURE\", \"restaurantId\": 999999}", evidence())
				.andExpect(status().isNotFound());
		report(token, "{\"type\": \"CLOSURE\"}", evidence())
				.andExpect(status().isBadRequest());
	}

	@Test
	void updateNeedsAtLeastOneField() throws Exception {
		report(token, "{\"type\": \"UPDATE\", \"restaurantId\": %d}".formatted(restaurantId))
				.andExpect(status().isBadRequest());

		report(token, "{\"type\": \"UPDATE\", \"restaurantId\": %d, \"name\": \"순대국밥집\"}".formatted(restaurantId))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("순대국밥집"))
				.andExpect(jsonPath("$.foodGroup").isEmpty());
	}

	@Test
	void updateWithAddressIsGeocoded() throws Exception {
		long id = reportedId(report(token, "{\"type\": \"UPDATE\", \"restaurantId\": %d, \"address\": \"문래로 2\"}"
				.formatted(restaurantId)).andExpect(status().isCreated()));

		assertThat(jdbc.queryForObject("SELECT lng FROM store_report WHERE id = ?", Double.class, id))
				.isEqualTo(126.8947);
	}

	@Test
	void pendingLimitIsFive() throws Exception {
		for (int i = 0; i < 5; i++) {
			report(token, newStore("새 가게 " + i)).andExpect(status().isCreated());
		}

		report(token, newStore("여섯째"))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("TOO_MANY_PENDING_REPORTS"));
	}

	@Test
	void addressIsNotLookedUpOnceOverTheLimit() throws Exception {
		for (int i = 0; i < 5; i++) {
			report(token, newStore("새 가게 " + i)).andExpect(status().isCreated());
		}

		report(token, newStore("여섯째")).andExpect(status().isTooManyRequests());

		verify(geocodeService, times(5)).geocode(anyString());
	}

	@Test
	void evidenceIsOnlyForClosure() throws Exception {
		report(token, newStore("새 분식"), evidence())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("EVIDENCE_ONLY_FOR_CLOSURE"));
		report(token, "{\"type\": \"UPDATE\", \"restaurantId\": %d, \"name\": \"새 이름\"}".formatted(restaurantId), evidence())
				.andExpect(status().isBadRequest());
	}

	@Test
	void duplicatePendingForSameRestaurantIs409() throws Exception {
		report(token, closure(), evidence()).andExpect(status().isCreated());

		report(token, "{\"type\": \"UPDATE\", \"restaurantId\": %d, \"name\": \"새 이름\"}".formatted(restaurantId))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_PENDING_REPORT"));
	}

	@Test
	void otherMembersMayReportTheSameRestaurant() throws Exception {
		report(token, closure(), evidence()).andExpect(status().isCreated());

		report(tokenOf(insertUser("다른 회원")), closure(), evidence()).andExpect(status().isCreated());
	}

	@Test
	void evidenceIsStoredPrivately() throws Exception {
		String body = report(token, closure(), evidence()).andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();
		clearPersistenceContext();
		String path = jdbc.queryForObject("SELECT stored_path FROM image WHERE purpose = 'STORE_EVIDENCE' AND target_id = ?",
				String.class, id);

		assertThat(body).doesNotContain(path);
		assertThat(Files.exists(TestImages.PRIVATE_UPLOAD_DIR.resolve(path))).isTrue();
		assertThat(Files.exists(TestImages.UPLOAD_DIR.resolve(path))).isFalse();
		mockMvc.perform(get("/uploads/" + path)).andExpect(status().isNotFound());
	}

	@Test
	void myReportsAreListedNewestFirst() throws Exception {
		report(token, newStore("첫째")).andExpect(status().isCreated());
		report(token, newStore("둘째")).andExpect(status().isCreated());
		report(tokenOf(insertUser("남")), newStore("남의 제보")).andExpect(status().isCreated());

		mockMvc.perform(get("/api/users/me/store-reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].name").value("둘째"))
				.andExpect(jsonPath("$.content[1].name").value("첫째"));
	}

	@Test
	void cancelOnlyWhilePendingAndOwn() throws Exception {
		long id = reportedId(report(token, closure(), evidence()));

		mockMvc.perform(delete("/api/store-reports/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOf(insertUser("남"))))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/store-reports/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNoContent());
		clearPersistenceContext();

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM store_report", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'STORE_EVIDENCE'", Integer.class))
				.isZero();
	}

	@Test
	void cannotCancelAfterReview() throws Exception {
		long id = reportedId(report(token, newStore("새 분식")));
		jdbc.update("UPDATE store_report SET status = 'REJECTED' WHERE id = ?", id);
		clearPersistenceContext();

		mockMvc.perform(delete("/api/store-reports/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("STORE_REPORT_NOT_PENDING"));
	}

	@Test
	void requiresLogin() throws Exception {
		report(null, newStore("새 분식")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users/me/store-reports")).andExpect(status().isUnauthorized());
	}

	@Test
	void descriptionOver500Is400() throws Exception {
		String longText = String.join("", Collections.nCopies(501, "가"));

		report(token, "{\"type\": \"CLOSURE\", \"restaurantId\": %d, \"description\": \"%s\"}"
				.formatted(restaurantId, longText), evidence())
				.andExpect(status().isBadRequest());
	}

	@Test
	void unknownTypeIs400() throws Exception {
		report(token, "{\"type\": \"MOVE\", \"restaurantId\": %d}".formatted(restaurantId))
				.andExpect(status().isBadRequest());
	}

}

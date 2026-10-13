package com.calledshot.storereport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.image.TestImages;
import com.calledshot.location.GeocodeService;
import com.calledshot.location.dto.GeocodeResponse;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class StoreReportReviewTest extends IntegrationTest {

	@MockitoBean
	GeocodeService geocodeService;

	private String token;
	private String adminToken;
	private long restaurantId;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별빛");
		token = accessTokenFor("me@calledshot.test");
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		restaurantId = insertRestaurant("9001", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779);
		when(geocodeService.geocode(anyString())).thenReturn(new GeocodeResponse(37.5180, 126.8947, "문래동"));
	}

	private long report(String json, MockMultipartFile... files) throws Exception {
		var request = multipart("/api/store-reports").file(jsonPart(json));
		for (MockMultipartFile file : files) {
			request.file(file);
		}
		String body = mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private long closureReport() throws Exception {
		return report("{\"type\": \"CLOSURE\", \"restaurantId\": %d}".formatted(restaurantId),
				TestImages.png("evidence", 10, 10), TestImages.png("evidence", 12, 12));
	}

	private ResultActions approve(String accessToken, long id) throws Exception {
		return mockMvc.perform(post("/api/admin/store-reports/{id}/approve", id)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	private ResultActions reject(long id, String reasonJson) throws Exception {
		return mockMvc.perform(post("/api/admin/store-reports/{id}/reject", id)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(reasonJson));
	}

	private Map<String, Object> restaurantRow(long id) {
		clearPersistenceContext();
		return jdbc.queryForMap("SELECT * FROM restaurant WHERE id = ?", id);
	}

	@Test
	void queueListsPendingOldestFirstWithEvidence() throws Exception {
		long first = closureReport();
		report("{\"type\": \"NEW\", \"name\": \"새 분식\", \"foodGroup\": \"SNACK\", \"address\": \"문래로 1\"}");

		mockMvc.perform(get("/api/admin/store-reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].id").value(first))
				.andExpect(jsonPath("$.content[0].type").value("CLOSURE"))
				.andExpect(jsonPath("$.content[0].nickname").value("별빛"))
				.andExpect(jsonPath("$.content[0].restaurantName").value("국밥집"))
				.andExpect(jsonPath("$.content[0].evidenceIds.length()").value(2))
				.andExpect(jsonPath("$.content[1].name").value("새 분식"))
				.andExpect(jsonPath("$.content[1].lat").value(37.518));

		mockMvc.perform(get("/api/admin/store-reports").param("type", "NEW")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.content.length()").value(1));
	}

	@Test
	void approvingNewCreatesMemberRestaurant() throws Exception {
		long id = report("{\"type\": \"NEW\", \"name\": \"새 분식\", \"foodGroup\": \"SNACK\", \"address\": \"문래로 1\"}");

		String body = approve(adminToken, id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andReturn().getResponse().getContentAsString();

		long created = ((Number) JsonPath.read(body, "$.restaurantId")).longValue();
		assertThat(restaurantRow(created))
				.containsEntry("source", "MEMBER")
				.containsEntry("name", "새 분식")
				.containsEntry("food_group", "SNACK")
				.containsEntry("category_name", "분식")
				.containsEntry("road_address", "문래로 1");
		assertThat(restaurantRow(created).get("source_id")).isNull();
	}

	@Test
	void approvingClosureHidesRestaurant() throws Exception {
		long id = closureReport();

		approve(adminToken, id).andExpect(status().isOk());

		assertThat(restaurantRow(restaurantId)).containsEntry("hidden", true).containsEntry("hidden_reason", "폐업");
	}

	@Test
	void approvingUpdateAppliesGivenFieldsAndMarksTheRow() throws Exception {
		long id = report("{\"type\": \"UPDATE\", \"restaurantId\": %d, \"name\": \"순대국밥\", \"address\": \"문래로 2\"}"
				.formatted(restaurantId));

		approve(adminToken, id).andExpect(status().isOk());

		assertThat(restaurantRow(restaurantId))
				.containsEntry("name", "순대국밥")
				.containsEntry("food_group", "KOREAN")
				.containsEntry("road_address", "문래로 2")
				.containsEntry("updated_by_member", true);
		assertThat(((Number) restaurantRow(restaurantId).get("lng")).doubleValue()).isEqualTo(126.8947);
	}

	@Test
	void approvingGroupChangeAlsoRenamesCategory() throws Exception {
		long id = report("{\"type\": \"UPDATE\", \"restaurantId\": %d, \"foodGroup\": \"CHINESE\"}".formatted(restaurantId));

		approve(adminToken, id).andExpect(status().isOk());

		assertThat(restaurantRow(restaurantId))
				.containsEntry("food_group", "CHINESE")
				.containsEntry("category_name", "중식");
	}

	@Test
	void rejectNeedsReason() throws Exception {
		long id = closureReport();

		reject(id, "{\"reason\": \" \"}").andExpect(status().isBadRequest());
		reject(id, "{\"reason\": \"사진으로는 알 수 없어요\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"))
				.andExpect(jsonPath("$.rejectReason").value("사진으로는 알 수 없어요"));

		assertThat(restaurantRow(restaurantId)).containsEntry("hidden", false);
	}

	@Test
	void reviewedReportCannotBeReviewedAgain() throws Exception {
		long id = closureReport();
		approve(adminToken, id).andExpect(status().isOk());

		approve(adminToken, id)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("STORE_REPORT_NOT_PENDING"));
		reject(id, "{\"reason\": \"늦게 반려\"}").andExpect(status().isConflict());
	}

	@Test
	void reviewIsLoggedOnce() throws Exception {
		long id = closureReport();

		approve(adminToken, id).andExpect(status().isOk());

		clearPersistenceContext();
		assertThat(jdbc.queryForList(
				"SELECT action FROM admin_action_log WHERE target_type = 'STORE_REPORT' AND target_id = ?", String.class, id))
				.containsExactly("APPROVE_STORE_REPORT");
	}

	@Test
	void adminSeesEvidenceWithoutCaching() throws Exception {
		long id = closureReport();
		clearPersistenceContext();
		long imageId = jdbc.queryForObject(
				"SELECT id FROM image WHERE purpose = 'STORE_EVIDENCE' AND target_id = ? ORDER BY sort_order LIMIT 1",
				Long.class, id);

		mockMvc.perform(get("/api/admin/store-reports/{id}/evidence/{imageId}", id, imageId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
		mockMvc.perform(get("/api/admin/store-reports/{id}/evidence/{imageId}", id + 1000, imageId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void onlyAdmins() throws Exception {
		long id = closureReport();

		mockMvc.perform(get("/api/admin/store-reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isForbidden());
		approve(token, id).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/store-reports/{id}/evidence/1", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isForbidden());
	}

}

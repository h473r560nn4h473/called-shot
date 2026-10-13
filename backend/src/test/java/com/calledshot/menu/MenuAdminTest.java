package com.calledshot.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class MenuAdminTest extends IntegrationTest {

	private long restaurantId;
	private String memberToken;
	private String adminToken;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
	}

	private ResultActions edit(String token, long menuId, String name, Integer price) throws Exception {
		return mockMvc.perform(put("/api/admin/menus/{id}", menuId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \"%s\", \"price\": %s}".formatted(name, price)));
	}

	private String detail() throws Exception {
		clearPersistenceContext();
		return mockMvc.perform(get("/api/restaurants/{id}", restaurantId)).andReturn().getResponse().getContentAsString();
	}

	/** 메뉴 하나짜리 신청을 올리고 승인한 뒤 그 신청의 메뉴판 사진 주소. 승인 시각이 겹치지 않게 시계를 1분 넘긴다. */
	private String approvedPhoto(String menuName) throws Exception {
		long id = submittedMenus(memberToken, restaurantId, "[{\"name\": \"" + menuName + "\"}]");
		clock.advance(Duration.ofMinutes(1));
		String body = approveAllMenus(adminToken, id).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.photoUrl");
	}

	private long submissionIdOf(String photoUrl) {
		return jdbc.queryForObject("SELECT s.id FROM menu_submission s JOIN image i ON i.id = s.image_id"
				+ " WHERE CONCAT('/uploads/', i.stored_path) = ?", Long.class, photoUrl);
	}

	@Test
	void adminEditsMenu() throws Exception {
		long menuId = insertMenu(restaurantId, "김치찌개", 8000);

		edit(adminToken, menuId, " 김치  찌개 ", 9000)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("김치 찌개"))
				.andExpect(jsonPath("$.price").value(9000));

		assertThat((List<String>) JsonPath.read(detail(), "$.menus[*].name")).containsExactly("김치 찌개");
	}

	@Test
	void renamingToExistingNameIs409() throws Exception {
		insertMenu(restaurantId, "Pasta", 15000);
		long other = insertMenu(restaurantId, "리조또", 16000);

		edit(adminToken, other, "pasta", 16000)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_MENU"));
	}

	@Test
	void deletedMenuDisappearsAndNameCanComeBack() throws Exception {
		long menuId = insertMenu(restaurantId, "김치찌개", 8000);

		mockMvc.perform(delete("/api/admin/menus/{id}", menuId).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		assertThat((List<String>) JsonPath.read(detail(), "$.menus")).isEmpty();
		// 지운 메뉴와 같은 이름은 다시 등록할 수 있다.
		long id = submittedMenus(memberToken, restaurantId, "[{\"name\": \"김치찌개\"}]");
		approveAllMenus(adminToken, id).andExpect(status().isOk());
		assertThat((List<String>) JsonPath.read(detail(), "$.menus[*].name")).containsExactly("김치찌개");
	}

	@Test
	void editingDeletedMenuIs404() throws Exception {
		long menuId = insertMenu(restaurantId, "김치찌개", 8000, false, true);

		edit(adminToken, menuId, "김치찌개", 9000).andExpect(status().isNotFound());
	}

	@Test
	void membersCannotManageMenus() throws Exception {
		long menuId = insertMenu(restaurantId, "김치찌개", 8000);

		edit(memberToken, menuId, "된장찌개", 8000).andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/admin/menus/{id}", menuId).header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void detailShowsOnlyLatestApprovedPhoto() throws Exception {
		assertThat((Object) JsonPath.read(detail(), "$.menuBoardPhotoUrl")).isNull();

		approvedPhoto("첫째");
		String latest = approvedPhoto("둘째");
		submittedMenus(memberToken, restaurantId, "[{\"name\": \"대기중\"}]");

		assertThat((String) JsonPath.read(detail(), "$.menuBoardPhotoUrl")).isEqualTo(latest);
	}

	@Test
	void removingLatestPhotoShowsPrevious() throws Exception {
		String previous = approvedPhoto("첫째");
		String latest = approvedPhoto("둘째");

		mockMvc.perform(delete("/api/admin/menu-submissions/{id}/photo", submissionIdOf(latest))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		assertThat((String) JsonPath.read(detail(), "$.menuBoardPhotoUrl")).isEqualTo(previous);
		// 사진만 내리고 메뉴는 그대로 둔다.
		assertThat((List<String>) JsonPath.read(detail(), "$.menus[*].name")).containsExactly("첫째", "둘째");
	}

	@Test
	void onlyLatestTwoPhotosAreKept() throws Exception {
		String oldest = approvedPhoto("첫째");
		long oldestSubmission = submissionIdOf(oldest);
		approvedPhoto("둘째");
		approvedPhoto("셋째");

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'MENU_BOARD'", Integer.class))
				.isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT image_id FROM menu_submission WHERE id = ?", Long.class, oldestSubmission))
				.isNull();
		// 신청 기록과 메뉴는 남는다.
		assertThat(jdbc.queryForObject("SELECT status FROM menu_submission WHERE id = ?", String.class, oldestSubmission))
				.isEqualTo("APPROVED");
	}

}

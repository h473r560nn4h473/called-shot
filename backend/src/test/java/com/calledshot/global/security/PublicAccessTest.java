package com.calledshot.global.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.calledshot.support.IntegrationTest;

/** 보안 설정을 넣은 뒤에도 비회원 공개 API는 그대로 열려 있고 보호 API는 JSON 401을 준다. */
class PublicAccessTest extends IntegrationTest {

	@Test
	void pickStaysPublic() throws Exception {
		mockMvc.perform(get("/api/picks").param("lat", "37.5178").param("lng", "126.8863").param("radius", "300"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NO_RESTAURANT_IN_RADIUS"));
	}

	@Test
	void restaurantDetailStaysPublic() throws Exception {
		mockMvc.perform(get("/api/restaurants/{id}", 999_999))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"));
	}

	@Test
	void protectedApiWithoutLoginIs401Json() throws Exception {
		mockMvc.perform(get("/api/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
	}

	@Test
	void unknownAuthEndpointRequiresLogin() throws Exception {
		// /api/auth 아래라도 로그인·재발급·로그아웃 외의 경로는 자동으로 열리지 않는다.
		mockMvc.perform(get("/api/auth/link"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

}

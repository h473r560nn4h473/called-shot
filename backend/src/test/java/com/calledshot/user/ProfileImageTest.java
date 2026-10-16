package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class ProfileImageTest extends IntegrationTest {

	private long userId;
	private String token;

	@BeforeEach
	void loginUser() throws Exception {
		userId = signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private ResultActions upload(MockMultipartFile file) throws Exception {
		return mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/profile-image")
				.file(file)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	@Test
	void uploadSetsProfileImage() throws Exception {
		String body = upload(TestImages.png(800, 600))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profileImageUrl").value(startsWith("/uploads/profile/")))
				.andReturn().getResponse().getContentAsString();
		String url = JsonPath.read(body, "$.profileImageUrl");

		assertThat(Files.exists(TestImages.fileOf(url))).isTrue();
		clearPersistenceContext();
		Map<String, Object> row = jdbc.queryForMap(
				"SELECT i.purpose, i.width, i.height, i.uploader_id FROM users u JOIN image i ON i.id = u.profile_image_id WHERE u.id = ?",
				userId);
		assertThat(row).containsEntry("purpose", "PROFILE").containsEntry("width", 400).containsEntry("height", 300);
		assertThat(((Number) row.get("uploader_id")).longValue()).isEqualTo(userId);
		mockMvc.perform(get(url))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"))
				// 주소마다 내용이 바뀌지 않으므로 브라우저가 한동안 다시 받지 않는다
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=604800, public"));
	}

	@Test
	void meShowsProfileImageUrl() throws Exception {
		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(jsonPath("$.profileImageUrl").doesNotExist());

		upload(TestImages.png(10, 10));

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(jsonPath("$.profileImageUrl").isString());
	}

	@Test
	void nonImageIs400() throws Exception {
		upload(new MockMultipartFile("file", "photo.png", "image/png", "not an image".getBytes()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("UNSUPPORTED_IMAGE"));
	}

	@Test
	void overTenMegabytesIs413() throws Exception {
		upload(new MockMultipartFile("file", "big.png", "image/png", new byte[10 * 1024 * 1024 + 1]))
				.andExpect(status().isPayloadTooLarge())
				.andExpect(jsonPath("$.code").value("IMAGE_TOO_LARGE"));
	}

	@Test
	void missingFileIs400() throws Exception {
		mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/profile-image")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest());
	}

	@Test
	void uploadRequiresLogin() throws Exception {
		mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/profile-image").file(TestImages.png(10, 10)))
				.andExpect(status().isUnauthorized());
	}

}

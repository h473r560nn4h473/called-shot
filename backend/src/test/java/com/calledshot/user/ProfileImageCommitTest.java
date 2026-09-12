package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/**
 * 이전 이미지 파일은 DB 변경이 커밋된 뒤에 지운다(롤백되면 파일만 사라지는 일을 막으려고).
 * 테스트 트랜잭션 안에서는 커밋이 일어나지 않으므로 트랜잭션 없이 돌린다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProfileImageCommitTest extends IntegrationTest {

	private static final String EMAIL = "profile@calledshot.test";

	private long userId;
	private String token;

	@BeforeEach
	void loginUser() throws Exception {
		userId = signUp(EMAIL, "프로필확인");
		token = accessTokenFor(EMAIL);
	}

	@AfterEach
	void cleanUp() throws Exception {
		// 커밋된 이미지는 테스트가 끝나도 남으므로 파일까지 직접 지운다.
		for (String path : jdbc.queryForList("SELECT stored_path FROM image WHERE uploader_id = ?", String.class, userId)) {
			Files.deleteIfExists(TestImages.UPLOAD_DIR.resolve(path));
		}
		jdbc.update("UPDATE users SET profile_image_id = NULL WHERE id = ?", userId);
		jdbc.update("DELETE FROM image WHERE uploader_id = ?", userId);
		jdbc.update("DELETE FROM refresh_token WHERE user_id = ?", userId);
		jdbc.update("DELETE FROM users WHERE id = ?", userId);
		jdbc.update("DELETE FROM email_verification WHERE email = ?", EMAIL);
	}

	private String uploadedUrl() throws Exception {
		String body = mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/profile-image")
						.file(TestImages.png(10, 10))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.profileImageUrl");
	}

	private int imageRows() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE uploader_id = ?", Integer.class, userId);
	}

	@Test
	void replacingDeletesOldFile() throws Exception {
		String first = uploadedUrl();
		String second = uploadedUrl();

		assertThat(Files.exists(TestImages.fileOf(first))).isFalse();
		assertThat(Files.exists(TestImages.fileOf(second))).isTrue();
		assertThat(imageRows()).isEqualTo(1);
	}

	@Test
	void deleteRemovesImage() throws Exception {
		String url = uploadedUrl();

		mockMvc.perform(delete("/api/users/me/profile-image").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(jsonPath("$.profileImageUrl").doesNotExist());
		assertThat(Files.exists(TestImages.fileOf(url))).isFalse();
		assertThat(imageRows()).isZero();
	}

	@Test
	void withdrawRemovesProfileImage() throws Exception {
		// 프로필 사진은 본인을 알아볼 수 있는 정보라 탈퇴할 때 함께 지운다.
		String url = uploadedUrl();

		mockMvc.perform(delete("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"password\": \"password1\"}"))
				.andExpect(status().isNoContent());

		assertThat(Files.exists(TestImages.fileOf(url))).isFalse();
		assertThat(imageRows()).isZero();
	}

}

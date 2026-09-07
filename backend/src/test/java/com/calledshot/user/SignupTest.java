package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

class SignupTest extends IntegrationTest {

	@Autowired
	PasswordEncoder passwordEncoder;

	private ResultActions signUp(String email, String password, String nickname) throws Exception {
		return mockMvc.perform(post("/api/users")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s", "nickname": "%s"}
						""".formatted(email, password, nickname)));
	}

	@Test
	void signsUpAndStoresEncodedPassword() throws Exception {
		signUp("me@calledshot.test", "password1", "별지기")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.email").value("me@calledshot.test"))
				.andExpect(jsonPath("$.nickname").value("별지기"));

		Map<String, Object> row = jdbc.queryForMap(
				"SELECT password_hash, role, status FROM users WHERE email = 'me@calledshot.test'");
		String hash = (String) row.get("password_hash");
		assertThat(hash).isNotEqualTo("password1");
		assertThat(passwordEncoder.matches("password1", hash)).isTrue();
		assertThat(row).containsEntry("role", "USER").containsEntry("status", "ACTIVE");
	}

	@Test
	void emailIsTrimmedAndLowercased() throws Exception {
		signUp(" Me@CalledShot.TEST ", "password1", "별지기")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("me@calledshot.test"));
	}

	@Test
	void adminEmailGetsAdminRole() throws Exception {
		signUp("admin@calledshot.test", "password1", "관리자").andExpect(status().isCreated());

		String role = jdbc.queryForObject("SELECT role FROM users WHERE email = 'admin@calledshot.test'", String.class);
		assertThat(role).isEqualTo("ADMIN");
	}

	@Test
	void duplicateEmailIs409() throws Exception {
		signUp("me@calledshot.test", "password1", "별지기").andExpect(status().isCreated());

		signUp("ME@calledshot.test", "password2", "다른닉네임")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"))
				.andExpect(jsonPath("$.message").value("이미 가입된 이메일입니다."));
	}

	@Test
	void duplicateNicknameIs409() throws Exception {
		signUp("me@calledshot.test", "password1", "별지기").andExpect(status().isCreated());

		signUp("you@calledshot.test", "password1", "별지기")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
	}

	@Test
	void weakPasswordIs400() throws Exception {
		signUp("me@calledshot.test", "abcdefgh", "별지기")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("password"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("비밀번호는 공백을 제외한 영문·숫자·특수문자 8~64자이며 영문과 숫자를 모두 포함해야 합니다."));
	}

	@Test
	void invalidNicknameIs400() throws Exception {
		signUp("me@calledshot.test", "password1", "닉네임!")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("nickname"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("닉네임은 2~12자의 한글, 영문, 숫자만 쓸 수 있습니다."));
	}

	@Test
	void existsChecksEmailAndNickname() throws Exception {
		signUp("me@calledshot.test", "password1", "별지기").andExpect(status().isCreated());

		mockMvc.perform(get("/api/users/exists").param("email", "ME@calledshot.test"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.exists").value(true));
		mockMvc.perform(get("/api/users/exists").param("email", "you@calledshot.test"))
				.andExpect(jsonPath("$.exists").value(false));
		mockMvc.perform(get("/api/users/exists").param("nickname", "별지기"))
				.andExpect(jsonPath("$.exists").value(true));
		mockMvc.perform(get("/api/users/exists"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void nonAsciiPasswordIs400() throws Exception {
		// BCrypt는 72바이트까지만 처리하므로 한글처럼 한 글자가 여러 바이트인 문자는 받지 않는다.
		signUp("me@calledshot.test", "a1" + "가".repeat(30), "별지기")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
	}

}

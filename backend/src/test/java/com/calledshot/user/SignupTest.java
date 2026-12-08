package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.auth.verification.VerificationPurpose;
import com.calledshot.auth.verification.VerificationTicketCookie;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class SignupTest extends IntegrationTest {

	@Autowired
	PasswordEncoder passwordEncoder;

	private ResultActions signUpWithToken(String token, String password, String nickname) throws Exception {
		return mockMvc.perform(post("/api/users")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"verificationToken": "%s", "password": "%s", "nickname": "%s", "agreedToTerms": true}
						""".formatted(token, password, nickname)));
	}

	private ResultActions signUpVerified(String email, String password, String nickname) throws Exception {
		return signUpWithToken(verifiedTokenFor(email, "SIGNUP"), password, nickname);
	}

	@Test
	void signsUpWithVerifiedEmail() throws Exception {
		signUpVerified("me@calledshot.test", "password1", "별지기")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.email").value("me@calledshot.test"))
				.andExpect(jsonPath("$.nickname").value("별지기"));

		Map<String, Object> row = jdbc.queryForMap(
				"SELECT password_hash, role, status, email_verified_at FROM users WHERE email = 'me@calledshot.test'");
		String hash = (String) row.get("password_hash");
		assertThat(hash).isNotEqualTo("password1");
		assertThat(passwordEncoder.matches("password1", hash)).isTrue();
		assertThat(row).containsEntry("role", "USER").containsEntry("status", "ACTIVE");
		assertThat(row.get("email_verified_at")).isNotNull();
	}

	@Test
	void signupWithoutValidTokenIs400() throws Exception {
		signUpWithToken("not-a-real-token", "password1", "별지기")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isZero();
	}

	@Test
	void tokenCannotBeReusedForSecondAccount() throws Exception {
		String token = verifiedTokenFor("me@calledshot.test", "SIGNUP");
		signUpWithToken(token, "password1", "별지기").andExpect(status().isCreated());

		signUpWithToken(token, "password1", "다른닉네임")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
	}

	@Test
	void passwordResetTokenCannotSignUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		String resetToken = verifiedTokenFor("me@calledshot.test", "PASSWORD_RESET");

		signUpWithToken(resetToken, "password1", "다른닉네임")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
	}

	@Test
	void emailIsTrimmedAndLowercased() throws Exception {
		Cookie ticket = mockMvc.perform(post("/api/auth/email-verifications")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": \" Me@CalledShot.TEST \", \"purpose\": \"SIGNUP\"}"))
				.andReturn().getResponse().getCookie(VerificationTicketCookie.name(VerificationPurpose.SIGNUP));
		String body = mockMvc.perform(post("/api/auth/email-verifications/confirm")
						.cookie(ticket)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": \"ME@calledshot.test\", \"purpose\": \"SIGNUP\", \"code\": \"%s\"}"
								.formatted(lastCodeSentTo("me@calledshot.test"))))
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(body, "$.verificationToken");

		signUpWithToken(token, "password1", "별지기")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("me@calledshot.test"));
	}

	@Test
	void emailTakenAfterVerificationIs409() throws Exception {
		// 인증을 마친 뒤 가입하기 전에 같은 이메일로 다른 계정이 먼저 만들어진 경우
		String token = verifiedTokenFor("me@calledshot.test", "SIGNUP");
		jdbc.update("""
				INSERT INTO users (email, nickname, role, status, created_at, updated_at)
				VALUES ('me@calledshot.test', '먼저온회원', 'USER', 'ACTIVE', NOW(6), NOW(6))
				""");

		signUpWithToken(token, "password1", "별지기")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"))
				.andExpect(jsonPath("$.message").value("이미 가입된 전자우편입니다."));
	}

	@Test
	void duplicateNicknameIs409AndKeepsTokenUsable() throws Exception {
		signUp("you@calledshot.test", "별지기");
		String token = verifiedTokenFor("me@calledshot.test", "SIGNUP");

		signUpWithToken(token, "password1", "별지기")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
		// 닉네임만 바꿔 다시 시도할 수 있어야 한다(이메일 인증을 처음부터 다시 하지 않는다).
		signUpWithToken(token, "password1", "다른닉네임").andExpect(status().isCreated());
	}

	@Test
	void weakPasswordIs400() throws Exception {
		signUpWithToken("token", "abcdefgh", "별지기")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("password"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("비밀번호는 공백을 제외한 영문·숫자·특수문자 8~64자이며 영문과 숫자를 모두 포함해야 합니다."));
	}

	@Test
	void invalidNicknameIs400() throws Exception {
		signUpWithToken("token", "password1", "닉네임!")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("nickname"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("별명은 2~12자의 한글, 영문, 숫자만 쓸 수 있습니다."));
	}

	@Test
	void nonAsciiPasswordIs400() throws Exception {
		// BCrypt는 72바이트까지만 처리하므로 한글처럼 한 글자가 여러 바이트인 문자는 받지 않는다.
		signUpWithToken("token", "a1" + "가".repeat(30), "별지기")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
	}

	@Test
	void existsAcceptsNicknameOnly() throws Exception {
		signUp("me@calledshot.test", "별지기");

		mockMvc.perform(get("/api/users/exists").param("nickname", "별지기"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.exists").value(true));
		mockMvc.perform(get("/api/users/exists").param("nickname", "다른닉네임"))
				.andExpect(jsonPath("$.exists").value(false));
		// 이메일로는 가입 여부를 물어볼 수 없다(가입 여부는 인증 메일로만 알려 준다).
		mockMvc.perform(get("/api/users/exists").param("email", "me@calledshot.test"))
				.andExpect(status().isBadRequest());
	}

}

package com.calledshot.auth.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.support.IntegrationTest;

class EmailVerificationTest extends IntegrationTest {

	private static final String NEW_EMAIL = "new@calledshot.test";

	@Autowired
	EmailVerificationService emailVerificationService;

	private ResultActions request(String email, String purpose) throws Exception {
		return mockMvc.perform(post("/api/auth/email-verifications")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"%s\", \"purpose\": \"%s\"}".formatted(email, purpose)));
	}

	private ResultActions confirm(String email, String purpose, String code) throws Exception {
		return mockMvc.perform(post("/api/auth/email-verifications/confirm")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"%s\", \"purpose\": \"%s\", \"code\": \"%s\"}".formatted(email, purpose, code)));
	}

	private String wrongCode(String code) {
		return code.equals("000000") ? "000001" : "000000";
	}

	@Test
	void requestSendsSixDigitCode() throws Exception {
		request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
		assertThat(lastCodeSentTo(NEW_EMAIL)).matches("\\d{6}");
	}

	@Test
	void subjectStartsWithServiceName() throws Exception {
		request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());

		assertThat(mails.sentTo(NEW_EMAIL).getFirst().subject()).isEqualTo("[Called Shot] 성좌 등록 인증코드");
	}

	@Test
	void registeredEmailGetsNoticeInsteadOfCode() throws Exception {
		signUp("me@calledshot.test", "별지기");
		mails.clear();
		clock.advance(Duration.ofSeconds(61));

		request("me@calledshot.test", "SIGNUP").andExpect(status().isAccepted());

		String body = mails.sentTo("me@calledshot.test").getFirst().body();
		assertThat(body).contains("이미 가입된").doesNotContainPattern("\\d{6}");
	}

	@Test
	void passwordResetForUnknownEmailSendsNothing() throws Exception {
		request(NEW_EMAIL, "PASSWORD_RESET").andExpect(status().isAccepted());

		assertThat(mails.sentTo(NEW_EMAIL)).isEmpty();
	}

	@Test
	void passwordResetForLookAlikeEmailSendsNothing() throws Exception {
		signUp("me@calledshot.test", "별지기");
		mails.clear();
		clock.advance(Duration.ofSeconds(61));

		request("mé@calledshot.test", "PASSWORD_RESET").andExpect(status().isAccepted());

		assertThat(mails.sentTo("mé@calledshot.test")).isEmpty();
	}

	@Test
	void responsesLookTheSameForRegisteredAndNew() throws Exception {
		signUp("me@calledshot.test", "별지기");
		clock.advance(Duration.ofSeconds(61));

		MvcResult registered = request("me@calledshot.test", "SIGNUP").andReturn();
		MvcResult fresh = request(NEW_EMAIL, "SIGNUP").andReturn();

		assertThat(registered.getResponse().getStatus()).isEqualTo(fresh.getResponse().getStatus());
		assertThat(registered.getResponse().getContentAsString()).isEqualTo(fresh.getResponse().getContentAsString());
	}

	@Test
	void correctCodeReturnsToken() throws Exception {
		request(NEW_EMAIL, "SIGNUP");

		confirm(NEW_EMAIL, "SIGNUP", lastCodeSentTo(NEW_EMAIL))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.verificationToken").isString());
	}

	@Test
	void wrongCodeIs400() throws Exception {
		request(NEW_EMAIL, "SIGNUP");

		confirm(NEW_EMAIL, "SIGNUP", wrongCode(lastCodeSentTo(NEW_EMAIL)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"))
				.andExpect(jsonPath("$.message").value("인증코드가 올바르지 않거나 만료되었습니다."));
	}

	@Test
	void codeExpiresAfterTenMinutes() throws Exception {
		request(NEW_EMAIL, "SIGNUP");
		clock.advance(Duration.ofMinutes(11));

		confirm(NEW_EMAIL, "SIGNUP", lastCodeSentTo(NEW_EMAIL)).andExpect(status().isBadRequest());
	}

	@Test
	void fiveWrongAttemptsInvalidateCode() throws Exception {
		request(NEW_EMAIL, "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);
		for (int i = 0; i < 5; i++) {
			confirm(NEW_EMAIL, "SIGNUP", wrongCode(code)).andExpect(status().isBadRequest());
		}

		confirm(NEW_EMAIL, "SIGNUP", code).andExpect(status().isBadRequest());
	}

	@Test
	void noPendingCodeLooksLikeWrongCode() throws Exception {
		request(NEW_EMAIL, "SIGNUP");
		MvcResult wrong = confirm(NEW_EMAIL, "SIGNUP", wrongCode(lastCodeSentTo(NEW_EMAIL))).andReturn();

		MvcResult none = confirm("nobody@calledshot.test", "SIGNUP", "123456").andReturn();

		assertThat(none.getResponse().getStatus()).isEqualTo(wrong.getResponse().getStatus());
		assertThat(none.getResponse().getContentAsString()).isEqualTo(wrong.getResponse().getContentAsString());
	}

	@Test
	void newRequestReplacesOldCode() throws Exception {
		request(NEW_EMAIL, "SIGNUP");
		String first = lastCodeSentTo(NEW_EMAIL);
		clock.advance(Duration.ofSeconds(61));
		request(NEW_EMAIL, "SIGNUP");
		String second = lastCodeSentTo(NEW_EMAIL);

		if (!first.equals(second)) {
			confirm(NEW_EMAIL, "SIGNUP", first).andExpect(status().isBadRequest());
		}
		confirm(NEW_EMAIL, "SIGNUP", second).andExpect(status().isOk());
	}

	@Test
	void reRequestWithinOneMinuteSendsNothing() throws Exception {
		request(NEW_EMAIL, "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);

		request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
		confirm(NEW_EMAIL, "SIGNUP", code).andExpect(status().isOk());
	}

	@Test
	void atMostFiveCodesPerHour() throws Exception {
		// 다시 요청할 때마다 틀린 횟수가 0으로 돌아가므로 요청 횟수를 막지 않으면 코드를 끝없이 맞혀 볼 수 있다.
		for (int i = 0; i < 6; i++) {
			request(NEW_EMAIL, "PASSWORD_RESET");
			request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());
			clock.advance(Duration.ofSeconds(61));
		}
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(5);

		clock.advance(Duration.ofHours(1));
		request(NEW_EMAIL, "SIGNUP");
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(6);
	}

	@Test
	void tokenIsSingleUse() throws Exception {
		String token = verifiedTokenFor(NEW_EMAIL, "SIGNUP");

		assertThat(emailVerificationService.consume(token, VerificationPurpose.SIGNUP)).isEqualTo(NEW_EMAIL);
		assertThatThrownBy(() -> emailVerificationService.consume(token, VerificationPurpose.SIGNUP))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.INVALID_VERIFICATION_TOKEN);
	}

	@Test
	void tokenIsBoundToPurpose() throws Exception {
		String token = verifiedTokenFor(NEW_EMAIL, "SIGNUP");

		assertThatThrownBy(() -> emailVerificationService.consume(token, VerificationPurpose.PASSWORD_RESET))
				.isInstanceOf(BusinessException.class);
	}

}

package com.calledshot.auth.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.SecureTokens;
import com.calledshot.support.IntegrationTest;

class EmailVerificationTest extends IntegrationTest {

	private static final String NEW_EMAIL = "new@calledshot.test";

	@Autowired
	EmailVerificationService emailVerificationService;

	@Autowired
	PendingVerificationRequests pendingRequests;

	private static final String MY_ADDRESS = "127.0.0.1";
	private static final String OTHER_ADDRESS = "203.0.113.7";

	private ResultActions request(String email, String purpose) throws Exception {
		return request(email, purpose, MY_ADDRESS);
	}

	private ResultActions request(String email, String purpose, String remoteAddr) throws Exception {
		return request(email, purpose, remoteAddr, null);
	}

	/** ticket 이 있으면 그 표를 가진 브라우저가 다시 요청한다. */
	private ResultActions request(String email, String purpose, String remoteAddr, Cookie ticket) throws Exception {
		MockHttpServletRequestBuilder builder = post("/api/auth/email-verifications")
				.with(from(remoteAddr))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"%s\", \"purpose\": \"%s\"}".formatted(email, purpose));
		if (ticket != null) {
			builder.cookie(ticket);
		}
		return mockMvc.perform(builder);
	}

	private static RequestPostProcessor from(String remoteAddr) {
		return request -> {
			request.setRemoteAddr(remoteAddr);
			return request;
		};
	}

	/** 요청 응답이 브라우저에 준 표 쿠키. */
	private static Cookie ticketOf(ResultActions requested, String purpose) {
		return requested.andReturn().getResponse()
				.getCookie(VerificationTicketCookie.name(VerificationPurpose.valueOf(purpose)));
	}

	/** ticket 이 null 이면 표 없이(다른 브라우저에서) 확인한다. */
	private ResultActions confirm(String email, String purpose, String code, Cookie ticket) throws Exception {
		MockHttpServletRequestBuilder builder = post("/api/auth/email-verifications/confirm")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"%s\", \"purpose\": \"%s\", \"code\": \"%s\"}".formatted(email, purpose, code));
		if (ticket != null) {
			builder.cookie(ticket);
		}
		return mockMvc.perform(builder);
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
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");

		confirm(NEW_EMAIL, "SIGNUP", lastCodeSentTo(NEW_EMAIL), ticket)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.verificationToken").isString());
	}

	@Test
	void wrongCodeIs400() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");

		confirm(NEW_EMAIL, "SIGNUP", wrongCode(lastCodeSentTo(NEW_EMAIL)), ticket)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"))
				.andExpect(jsonPath("$.message").value("인증코드가 올바르지 않거나 만료되었습니다."));
	}

	@Test
	void codeExpiresAfterTenMinutes() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		clock.advance(Duration.ofMinutes(11));

		confirm(NEW_EMAIL, "SIGNUP", lastCodeSentTo(NEW_EMAIL), ticket).andExpect(status().isBadRequest());
	}

	@Test
	void fiveWrongAttemptsInvalidateCode() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);
		for (int i = 0; i < 5; i++) {
			confirm(NEW_EMAIL, "SIGNUP", wrongCode(code), ticket).andExpect(status().isBadRequest());
		}

		confirm(NEW_EMAIL, "SIGNUP", code, ticket).andExpect(status().isBadRequest());
	}

	@Test
	void noPendingCodeLooksLikeWrongCode() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		MvcResult wrong = confirm(NEW_EMAIL, "SIGNUP", wrongCode(lastCodeSentTo(NEW_EMAIL)), ticket).andReturn();

		MvcResult none = confirm("nobody@calledshot.test", "SIGNUP", "123456", null).andReturn();

		assertThat(none.getResponse().getStatus()).isEqualTo(wrong.getResponse().getStatus());
		assertThat(none.getResponse().getContentAsString()).isEqualTo(wrong.getResponse().getContentAsString());
	}

	@Test
	void newRequestReplacesOldCode() throws Exception {
		Cookie firstTicket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String first = lastCodeSentTo(NEW_EMAIL);
		clock.advance(Duration.ofSeconds(61));
		Cookie secondTicket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String second = lastCodeSentTo(NEW_EMAIL);

		confirm(NEW_EMAIL, "SIGNUP", first, firstTicket).andExpect(status().isBadRequest());
		confirm(NEW_EMAIL, "SIGNUP", second, secondTicket).andExpect(status().isOk());
	}

	@Test
	void reRequestWithinOneMinuteSendsNothing() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);

		request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
		confirm(NEW_EMAIL, "SIGNUP", code, ticket).andExpect(status().isOk());
	}

	@Test
	void atMostThreeCodesPerHourFromOneAddress() throws Exception {
		// 주소마다 세는 한도만 있으면 IP 하나가 서로 다른 주소로 Gmail 하루 한도를 채울 수 있다
		for (int i = 0; i < 4; i++) {
			request("spread" + i + "@calledshot.test", "SIGNUP", OTHER_ADDRESS).andExpect(status().isAccepted());
		}
		assertThat(mails.sentTo("spread2@calledshot.test")).hasSize(1);
		assertThat(mails.sentTo("spread3@calledshot.test")).isEmpty();

		// 용도가 달라도 같이 센다
		request("spread3@calledshot.test", "PASSWORD_RESET", OTHER_ADDRESS);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM email_verification WHERE email = ?", Integer.class,
				"spread3@calledshot.test")).isZero();

		// 다른 IP 는 그대로 받는다
		request("spread3@calledshot.test", "SIGNUP");
		assertThat(mails.sentTo("spread3@calledshot.test")).hasSize(1);

		clock.advance(Duration.ofHours(1));
		request("spread4@calledshot.test", "SIGNUP", OTHER_ADDRESS);
		assertThat(mails.sentTo("spread4@calledshot.test")).hasSize(1);
	}

	@Test
	void ipv6AddressesInOneSlash64CountTogether() throws Exception {
		for (int i = 1; i <= 4; i++) {
			request("v6-" + i + "@calledshot.test", "SIGNUP", "2001:db8:5:6::" + i);
		}
		assertThat(mails.sentTo("v6-3@calledshot.test")).hasSize(1);
		assertThat(mails.sentTo("v6-4@calledshot.test")).isEmpty();

		request("v6-4@calledshot.test", "SIGNUP", "2001:db8:5:7::1");
		assertThat(mails.sentTo("v6-4@calledshot.test")).hasSize(1);
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	void atMostFourHundredFiftyCodesPerDay(CapturedOutput output) throws Exception {
		// 서비스 전체가 Gmail 일반 계정의 하루 500통에 닿지 않게 한다. 이 상한에 닿는 테스트는 이것 하나뿐이어야 한다(경고 시각이 남는다).
		seedIssuedCodes(450);

		ResultActions blocked = request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());
		request("second@calledshot.test", "SIGNUP", OTHER_ADDRESS).andExpect(status().isAccepted());

		assertThat(ticketOf(blocked, "SIGNUP")).isNotNull();
		assertThat(mails.sentTo(NEW_EMAIL)).isEmpty();
		assertThat(mails.sentTo("second@calledshot.test")).isEmpty();
		// 공격 중 기록이 쌓이지 않게 경고는 한 번만 남긴다
		assertThat(output.getAll().split("하루 상한", -1)).hasSize(2);

		clock.advance(Duration.ofHours(24).plusMinutes(1));
		request(NEW_EMAIL, "SIGNUP");
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	void busyRequestTellsToTryAgain(CapturedOutput output) throws Exception {
		// 처리를 기다리는 요청이 가득 차면 조용히 버리지 않고 다시 시도하라고 알린다. 붐빔은 서비스 전체 상태라 어느 주소든 같은 답이다.
		int held = 0;
		while (pendingRequests.tryAdd()) {
			held++;
		}
		try {
			ResultActions busy = request(NEW_EMAIL, "SIGNUP")
					.andExpect(status().isServiceUnavailable())
					.andExpect(jsonPath("$.code").value("VERIFICATION_BUSY"))
					.andExpect(jsonPath("$.message").value("지금 인증 요청이 많습니다. 잠시 후 다시 시도해 주세요."));
			request("second@calledshot.test", "SIGNUP", OTHER_ADDRESS).andExpect(status().isServiceUnavailable());

			assertThat(ticketOf(busy, "SIGNUP")).isNull();
			assertThat(mails.sentTo(NEW_EMAIL)).isEmpty();
			assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM email_verification WHERE email IN (?, ?)", Integer.class,
					NEW_EMAIL, "second@calledshot.test")).isZero();
			// 공격 중 기록이 쌓이지 않게 경고는 한 번만 남긴다
			assertThat(output.getAll().split("인증 요청 대기", -1)).hasSize(2);
		}
		finally {
			for (int i = 0; i < held; i++) {
				pendingRequests.finish();
			}
		}

		request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
	}

	/** 다른 한도에 걸리지 않게 요청 대신 지금 발급한 코드 행을 바로 넣는다. */
	private void seedIssuedCodes(int count) {
		LocalDateTime now = LocalDateTime.now(clock);
		List<Object[]> rows = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			rows.add(new Object[] {"seed" + i + "@calledshot.test", SecureTokens.sha256Hex("seed"),
					now.plus(EmailVerificationService.CODE_TTL), now});
		}
		jdbc.batchUpdate("INSERT INTO email_verification (email, purpose, code_hash, expires_at, created_at)"
				+ " VALUES (?, 'SIGNUP', ?, ?, ?)", rows);
	}

	@Test
	void requestSetsTicketCookieForThePurpose() throws Exception {
		String setCookie = request(NEW_EMAIL, "SIGNUP").andReturn().getResponse().getHeader("Set-Cookie");

		assertThat(setCookie).startsWith("verification_signup=")
				.contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth/email-verifications", "Max-Age=600");
	}

	@Test
	void throttledRequestStillSetsTicket() throws Exception {
		request(NEW_EMAIL, "SIGNUP");

		ResultActions throttled = request(NEW_EMAIL, "SIGNUP").andExpect(status().isAccepted());

		assertThat(ticketOf(throttled, "SIGNUP")).isNotNull();
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
	}

	@Test
	void throttledReRequestKeepsMyCode() throws Exception {
		// 전자우편 다시 쓰기 뒤 1분 안에 다시 받기를 누른 경우다. 코드는 안 가고 앞서 받은 코드는 그대로 써야 한다.
		Cookie first = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);

		Cookie after = ticketOf(request(NEW_EMAIL, "SIGNUP", MY_ADDRESS, first), "SIGNUP");

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(1);
		confirm(NEW_EMAIL, "SIGNUP", code, after).andExpect(status().isOk());
	}

	@Test
	void reRequestFromSameBrowserReplacesOldCode() throws Exception {
		Cookie first = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String firstCode = lastCodeSentTo(NEW_EMAIL);
		clock.advance(Duration.ofSeconds(61));

		Cookie second = ticketOf(request(NEW_EMAIL, "SIGNUP", MY_ADDRESS, first), "SIGNUP");
		String secondCode = lastCodeSentTo(NEW_EMAIL);

		confirm(NEW_EMAIL, "SIGNUP", firstCode, second).andExpect(status().isBadRequest());
		confirm(NEW_EMAIL, "SIGNUP", secondCode, second).andExpect(status().isOk());
	}

	@Test
	void sameBrowserOnNewAddressUsesOnlyLatestCode() throws Exception {
		// 휴대폰 망이 바뀌어 IP 가 달라진 경우다. 앞 행은 무효가 안 되지만 같은 표의 마지막 코드만 받는다.
		Cookie first = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String firstCode = lastCodeSentTo(NEW_EMAIL);

		Cookie second = ticketOf(request(NEW_EMAIL, "SIGNUP", OTHER_ADDRESS, first), "SIGNUP");
		String secondCode = lastCodeSentTo(NEW_EMAIL);

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(2);
		confirm(NEW_EMAIL, "SIGNUP", firstCode, second).andExpect(status().isBadRequest());
		confirm(NEW_EMAIL, "SIGNUP", secondCode, second).andExpect(status().isOk());
	}

	@Test
	void malformedTicketIsReplaced() throws Exception {
		Cookie bad = new Cookie(VerificationTicketCookie.name(VerificationPurpose.SIGNUP), "bad");

		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP", MY_ADDRESS, bad), "SIGNUP");

		assertThat(ticket.getValue()).matches("[A-Za-z0-9_-]{43}");
		confirm(NEW_EMAIL, "SIGNUP", lastCodeSentTo(NEW_EMAIL), ticket).andExpect(status().isOk());
	}

	@Test
	void confirmWithoutTicketLooksLikeWrongCode() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);

		confirm(NEW_EMAIL, "SIGNUP", code, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"));
		confirm(NEW_EMAIL, "SIGNUP", code, ticket).andExpect(status().isOk());
	}

	@Test
	void wrongCodesWithoutTicketDoNotUseUpMyAttempts() throws Exception {
		// 남이 내 주소로 틀린 코드를 넣어 내가 받은 코드를 못 쓰게 만들던 문제
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);
		for (int i = 0; i < 5; i++) {
			confirm(NEW_EMAIL, "SIGNUP", wrongCode(code), null).andExpect(status().isBadRequest());
		}

		confirm(NEW_EMAIL, "SIGNUP", code, ticket).andExpect(status().isOk());
	}

	@Test
	void ticketForAnotherEmailIsRejected() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");

		confirm("other@calledshot.test", "SIGNUP", lastCodeSentTo(NEW_EMAIL), ticket).andExpect(status().isBadRequest());
	}

	@Test
	void signupAndResetKeepTheirOwnTickets() throws Exception {
		signUp("me@calledshot.test", "별지기");
		clock.advance(Duration.ofSeconds(61));
		Cookie signupTicket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String signupCode = lastCodeSentTo(NEW_EMAIL);
		Cookie resetTicket = ticketOf(request("me@calledshot.test", "PASSWORD_RESET"), "PASSWORD_RESET");
		String resetCode = lastCodeSentTo("me@calledshot.test");

		Cookie signupTicketAsReset = new Cookie(VerificationTicketCookie.name(VerificationPurpose.PASSWORD_RESET),
				signupTicket.getValue());
		confirm("me@calledshot.test", "PASSWORD_RESET", resetCode, signupTicketAsReset).andExpect(status().isBadRequest());
		confirm(NEW_EMAIL, "SIGNUP", signupCode, signupTicket).andExpect(status().isOk());
		confirm("me@calledshot.test", "PASSWORD_RESET", resetCode, resetTicket).andExpect(status().isOk());
	}

	@Test
	void requestsFromAnotherAddressDoNotUseUpMyHourlyLimit() throws Exception {
		// 남이 내 주소로 여러 번 요청해 한 시간 동안 내 코드를 막던 문제. 남의 IP 는 한 시간에 3번까지 보낼 수 있다.
		for (int i = 0; i < 3; i++) {
			request(NEW_EMAIL, "SIGNUP", OTHER_ADDRESS);
			clock.advance(Duration.ofSeconds(61));
		}
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(3);

		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(4);
		confirm(NEW_EMAIL, "SIGNUP", lastCodeSentTo(NEW_EMAIL), ticket).andExpect(status().isOk());
	}

	@Test
	void requestFromAnotherAddressDoesNotCancelMyCode() throws Exception {
		Cookie ticket = ticketOf(request(NEW_EMAIL, "SIGNUP"), "SIGNUP");
		String code = lastCodeSentTo(NEW_EMAIL);

		request(NEW_EMAIL, "SIGNUP", OTHER_ADDRESS);

		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(2);
		confirm(NEW_EMAIL, "SIGNUP", code, ticket).andExpect(status().isOk());
	}

	@Test
	void atMostTenCodesPerDayPerEmail() throws Exception {
		// 여러 IP 를 합쳐도 한 주소로 가는 메일과 맞혀 볼 수 있는 코드 수(하루 10 x 5번)는 묶는다. IP 하나는 한 주소에 하루 3번까지다.
		int[] perAddress = {3, 3, 3, 1};
		for (int address = 1; address <= perAddress.length; address++) {
			for (int i = 0; i < perAddress[address - 1]; i++) {
				request(NEW_EMAIL, "SIGNUP", "198.51.100." + address);
				clock.advance(Duration.ofSeconds(61));
			}
		}
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(10);

		request(NEW_EMAIL, "SIGNUP", "198.51.100.5");
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(10);
		// 다른 주소는 상관없다
		request("other@calledshot.test", "SIGNUP", "198.51.100.5");
		assertThat(mails.sentTo("other@calledshot.test")).hasSize(1);

		clock.advance(Duration.ofHours(24));
		request(NEW_EMAIL, "SIGNUP", "198.51.100.5");
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(11);
	}

	@Test
	void oneAddressGivesAtMostThreeCodesPerDayToAnEmail() throws Exception {
		// 하루 상한만 있으면 IP 하나가 시간을 나눠 한 주소의 하루 몫을 다 써서 그 주소를 매일 막을 수 있다
		for (int i = 0; i < 4; i++) {
			request(NEW_EMAIL, "SIGNUP", OTHER_ADDRESS);
			clock.advance(Duration.ofMinutes(61));
		}
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(3);

		// 주인은 그대로 받는다
		request(NEW_EMAIL, "SIGNUP");
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(4);

		clock.advance(Duration.ofHours(24));
		request(NEW_EMAIL, "SIGNUP", OTHER_ADDRESS);
		assertThat(mails.sentTo(NEW_EMAIL)).hasSize(5);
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

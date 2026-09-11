package com.calledshot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.support.IntegrationTest;

/**
 * 재발급 API(/api/auth/reissue)를 거쳐도 토큰 삭제가 실제로 커밋되는지 확인한다.
 * 서비스가 예외를 던지는 경로라서 테스트 트랜잭션 안에서는 롤백 여부를 알 수 없어 트랜잭션 없이 돌린다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReissueCommitTest extends IntegrationTest {

	private static final String COOKIE = "refresh_token";
	private static final String EMAIL = "reissue@calledshot.test";

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM refresh_token WHERE user_id IN (SELECT id FROM users WHERE email = ?)", EMAIL);
		jdbc.update("DELETE FROM users WHERE email = ?", EMAIL);
		jdbc.update("DELETE FROM email_verification WHERE email = ?", EMAIL);
	}

	private String loginCookie() throws Exception {
		return login(EMAIL, "password1").andReturn().getResponse().getCookie(COOKIE).getValue();
	}

	private int reissueStatus(String refreshToken) throws Exception {
		return mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie(COOKIE, refreshToken)))
				.andReturn().getResponse().getStatus();
	}

	@Test
	void reuseThroughEndpointRevokesOnlyThatDevice() throws Exception {
		signUp(EMAIL, "재발급확인");
		String phone = loginCookie();
		String laptop = loginCookie();
		String phoneNext = mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie(COOKIE, phone)))
				.andReturn().getResponse().getCookie(COOKIE).getValue();
		clock.advance(Duration.ofSeconds(31));

		assertThat(reissueStatus(phone)).isEqualTo(401);

		assertThat(reissueStatus(phoneNext)).isEqualTo(401);
		assertThat(reissueStatus(laptop)).isEqualTo(200);
	}

	@Test
	void suspendedUserReissueSignsOutEveryDevice() throws Exception {
		long userId = signUp(EMAIL, "재발급확인");
		String phone = loginCookie();
		loginCookie();
		jdbc.update("UPDATE users SET status = 'SUSPENDED', suspended_until = ? WHERE id = ?",
				Timestamp.valueOf(LocalDateTime.now(clock).plusDays(1)), userId);

		assertThat(reissueStatus(phone)).isEqualTo(401);

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?", Integer.class, userId))
				.isZero();
	}

}

package com.calledshot.auth;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.calledshot.support.IntegrationTest;

/**
 * 없는 이메일일 때만 비밀번호 비교(BCrypt로 수십~수백 ms)를 건너뛰면 응답 시간 차이로 가입 여부가 드러난다.
 * 그래서 없는 이메일이어도 같은 비교를 한 번 하는지 확인한다.
 */
class LoginTimingTest extends IntegrationTest {

	@MockitoSpyBean
	PasswordEncoder passwordEncoder;

	@Test
	void unknownEmailStillRunsPasswordCheck() throws Exception {
		login("nobody@calledshot.test", "password1").andExpect(status().isUnauthorized());

		verify(passwordEncoder).matches(eq("password1"), anyString());
	}

}

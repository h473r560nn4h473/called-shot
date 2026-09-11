package com.calledshot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.support.IntegrationTest;

/**
 * 이미 회전된 토큰이 다시 오면(탈취 의심) 그 기기의 토큰 묶음을 지우고 예외를 던진다.
 * 예외 때문에 삭제까지 되돌려지면 안 되므로 테스트 트랜잭션 없이 실제 커밋 결과를 확인한다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RefreshTokenReuseCommitTest extends IntegrationTest {

	@Autowired
	RefreshTokenService refreshTokenService;

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM refresh_token WHERE user_id IN (SELECT id FROM users WHERE email = 'reuse@calledshot.test')");
		jdbc.update("DELETE FROM users WHERE email = 'reuse@calledshot.test'");
		jdbc.update("DELETE FROM email_verification WHERE email = 'reuse@calledshot.test'");
	}

	@Test
	void reusingRotatedTokenRevokesWholeFamily() throws Exception {
		long userId = signUp("reuse@calledshot.test", "재사용확인");
		String first = refreshTokenService.issue(userId, "Chrome");
		String second = refreshTokenService.rotate(first).newRawToken();
		clock.advance(Duration.ofSeconds(31));

		assertThatThrownBy(() -> refreshTokenService.rotate(first)).isInstanceOf(BusinessException.class);

		assertThatThrownBy(() -> refreshTokenService.rotate(second)).isInstanceOf(BusinessException.class);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?", Integer.class, userId))
				.isZero();
	}

}

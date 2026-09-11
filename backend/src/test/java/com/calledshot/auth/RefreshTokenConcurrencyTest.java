package com.calledshot.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.support.IntegrationTest;

/**
 * 같은 Refresh 토큰으로 두 요청이 정확히 동시에 들어와도 새 토큰은 하나만 나가야 한다.
 * 둘 다 성공하면 토큰 묶음이 두 갈래로 나뉘어 훔친 토큰을 동시에 쓴 경우를 알아챌 수 없다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RefreshTokenConcurrencyTest extends IntegrationTest {

	@Autowired
	RefreshTokenService refreshTokenService;

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM refresh_token WHERE user_id IN (SELECT id FROM users WHERE email = 'race@calledshot.test')");
		jdbc.update("DELETE FROM users WHERE email = 'race@calledshot.test'");
		jdbc.update("DELETE FROM email_verification WHERE email = 'race@calledshot.test'");
	}

	@Test
	void onlyOneOfSimultaneousRotationsSucceeds() throws Exception {
		long userId = signUp("race@calledshot.test", "동시요청");
		String token = refreshTokenService.issue(userId, "Chrome");

		int attempts = 8;
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(attempts);
		List<Future<Boolean>> results = new ArrayList<>();
		for (int i = 0; i < attempts; i++) {
			results.add(executor.submit(() -> {
				start.await();
				try {
					refreshTokenService.rotate(token);
					return true;
				}
				catch (BusinessException e) {
					return false;
				}
			}));
		}
		start.countDown();
		int successes = 0;
		for (Future<Boolean> result : results) {
			successes += result.get() ? 1 : 0;
		}
		executor.shutdown();

		assertThat(successes).isEqualTo(1);
	}

}

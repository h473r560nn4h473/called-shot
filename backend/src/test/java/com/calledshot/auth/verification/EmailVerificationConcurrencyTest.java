package com.calledshot.auth.verification;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.security.SecureTokens;
import com.calledshot.support.IntegrationTest;
import com.calledshot.user.UserService;
import com.calledshot.user.dto.SignupRequest;

/**
 * 같은 코드·토큰으로 요청이 동시에 들어와도(버튼 두 번 누르기 등) 한 번만 성공하고 나머지는 500이 아닌 400이어야 한다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EmailVerificationConcurrencyTest extends IntegrationTest {

	private static final String EMAIL = "verify-race@calledshot.test";
	private static final int ATTEMPTS = 6;
	// 한 브라우저가 요청하고 같은 브라우저에서 동시에 확인하는 경우다
	private static final String TICKET = SecureTokens.sha256Hex("ticket");
	private static final String CLIENT = SecureTokens.sha256Hex("127.0.0.1");

	@Autowired
	EmailVerificationService emailVerificationService;

	@Autowired
	UserService userService;

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM users WHERE email = ?", EMAIL);
		jdbc.update("DELETE FROM email_verification WHERE email = ?", EMAIL);
	}

	/** 동시에 실행해 성공한 횟수. BusinessException 은 실패로 세고 그 밖의 예외는 테스트를 실패시킨다. */
	private int successesOf(IntFunction<Callable<?>> task) throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(ATTEMPTS);
		List<Future<Boolean>> results = new ArrayList<>();
		for (int i = 0; i < ATTEMPTS; i++) {
			Callable<?> call = task.apply(i);
			results.add(executor.submit(() -> {
				start.await();
				try {
					call.call();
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
		return successes;
	}

	@Test
	void simultaneousConfirmsIssueOneToken() throws Exception {
		emailVerificationService.request(EMAIL, VerificationPurpose.SIGNUP, TICKET, CLIENT);
		String code = lastCodeSentTo(EMAIL);

		int successes = successesOf(i -> () -> emailVerificationService.confirm(EMAIL, VerificationPurpose.SIGNUP, code, TICKET));

		assertThat(successes).isEqualTo(1);
	}

	@Test
	void simultaneousSignupsWithOneTokenCreateOneAccount() throws Exception {
		String token = verifiedTokenFor(EMAIL, "SIGNUP");

		int successes = successesOf(i -> () -> userService.signUp(new SignupRequest(token, "password1", "동시가입" + i, true)));

		assertThat(successes).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, EMAIL)).isEqualTo(1);
	}

	@Test
	void simultaneousWrongCodesCountEveryAttempt() throws Exception {
		emailVerificationService.request(EMAIL, VerificationPurpose.SIGNUP, TICKET, CLIENT);
		String code = lastCodeSentTo(EMAIL);
		String wrong = code.equals("000000") ? "000001" : "000000";

		successesOf(i -> () -> emailVerificationService.confirm(EMAIL, VerificationPurpose.SIGNUP, wrong, TICKET));

		// 여섯 번 동시에 틀렸으니 이미 5회를 넘겼다. 맞는 코드도 받지 않아야 한다.
		int successes = successesOf(i -> () -> emailVerificationService.confirm(EMAIL, VerificationPurpose.SIGNUP, code, TICKET));
		assertThat(successes).isZero();
	}

}

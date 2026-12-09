package com.calledshot.auth.verification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;

class PendingVerificationRequestsTest {

	@Test
	void addsUpToTheLimit() {
		PendingVerificationRequests pending = new PendingVerificationRequests(Clock.systemDefaultZone());
		for (int i = 0; i < PendingVerificationRequests.MAX_PENDING; i++) {
			assertThat(pending.tryAdd()).isTrue();
		}

		assertThat(pending.tryAdd()).isFalse();

		pending.finish();
		assertThat(pending.tryAdd()).isTrue();
	}

}

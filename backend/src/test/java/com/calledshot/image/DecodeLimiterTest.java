package com.calledshot.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

class DecodeLimiterTest {

	@Test
	void runsTaskWhenPermitIsFree() {
		DecodeLimiter limiter = new DecodeLimiter(1, Duration.ofMillis(100));

		assertThat(limiter.run(() -> "done")).isEqualTo("done");
	}

	@Test
	void busyWhenAllPermitsAreHeld() throws Exception {
		DecodeLimiter limiter = new DecodeLimiter(1, Duration.ofMillis(100));
		CountDownLatch holding = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		CompletableFuture<String> first = CompletableFuture.supplyAsync(() -> limiter.run(() -> {
			holding.countDown();
			awaitQuietly(release);
			return "first";
		}));
		holding.await();

		assertThatThrownBy(() -> limiter.run(() -> "second"))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.IMAGE_PROCESSING_BUSY);

		release.countDown();
		assertThat(first.get()).isEqualTo("first");
	}

	@Test
	void releasesPermitWhenTaskFails() {
		DecodeLimiter limiter = new DecodeLimiter(1, Duration.ofMillis(100));

		assertThatThrownBy(() -> limiter.run(() -> {
			throw new IllegalStateException("decode failed");
		})).isInstanceOf(IllegalStateException.class);

		assertThat(limiter.run(() -> "again")).isEqualTo("again");
	}

	private static void awaitQuietly(CountDownLatch latch) {
		try {
			latch.await();
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

}

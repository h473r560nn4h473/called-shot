package com.calledshot.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

class RandomConfigTest {

	@Test
	void sharedGeneratorDoesNotHoldStateOfItsOwn() {
		RandomGenerator generator = new RandomConfig().randomGenerator();

		// 여러 요청 스레드가 같은 빈을 쓰므로 빈 자체에 상태가 있는 구현(예: L32X64MixRandom)이면 안 된다.
		assertThat(generator.getClass().getName()).doesNotStartWith("jdk.random.");
		assertThat(generator).isNotInstanceOf(ThreadLocalRandom.class);
	}

	@Test
	void boundedValuesStayInRange() {
		RandomGenerator generator = new RandomConfig().randomGenerator();

		for (int i = 0; i < 1_000; i++) {
			assertThat(generator.nextInt(3)).isBetween(0, 2);
		}
	}

}

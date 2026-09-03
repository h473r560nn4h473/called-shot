package com.calledshot.global.config;

import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 무작위 선택에 쓰는 생성기. 빈으로 두어 테스트에서 결과를 고정할 수 있게 한다. */
@Configuration
public class RandomConfig {

	/**
	 * 빈은 모든 요청 스레드가 함께 쓰므로 상태를 가진 생성기를 그대로 넣으면 안전하지 않다.
	 * 호출할 때마다 현재 스레드 전용 ThreadLocalRandom에 맡긴다.
	 */
	@Bean
	public RandomGenerator randomGenerator() {
		return () -> ThreadLocalRandom.current().nextLong();
	}

}

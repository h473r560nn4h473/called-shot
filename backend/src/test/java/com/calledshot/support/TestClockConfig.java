package com.calledshot.support;

import java.time.Instant;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** 앱의 Clock 빈을 테스트용 MutableClock으로 바꿔 끼운다. */
@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfig {

	@Bean
	@Primary
	MutableClock mutableClock() {
		return new MutableClock(Instant.now(), ZoneId.of("Asia/Seoul"));
	}

}

package com.calledshot.global.config;

import java.util.random.RandomGenerator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 무작위 선택에 쓰는 생성기. 빈으로 두어 테스트에서 결과를 고정할 수 있게 한다. */
@Configuration
public class RandomConfig {

	@Bean
	public RandomGenerator randomGenerator() {
		return RandomGenerator.getDefault();
	}

}

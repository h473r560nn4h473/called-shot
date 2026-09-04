package com.calledshot.global.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 현재 시각을 빈으로 주입받아 쓴다. 테스트에서 시간을 고정하거나 흘려보낼 수 있게 하기 위해서다. */
@Configuration
public class TimeConfig {

	@Bean
	public Clock clock() {
		return Clock.system(ZoneId.of("Asia/Seoul"));
	}

}

package com.calledshot.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** @Async 메서드를 별도 스레드에서 실행하게 한다(실행기는 스프링 부트가 기본으로 만든 것을 쓴다). */
@Configuration
@EnableAsync
public class AsyncConfig {
}

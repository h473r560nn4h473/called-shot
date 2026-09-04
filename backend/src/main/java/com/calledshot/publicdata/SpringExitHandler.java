package com.calledshot.publicdata;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/** 스프링을 정상 종료(빈 정리)한 뒤 종료 코드를 넘기며 프로세스를 끝낸다. */
@Component
@RequiredArgsConstructor
class SpringExitHandler implements ImportRunner.ExitHandler {

	private final ConfigurableApplicationContext context;

	@Override
	public void exit(int code) {
		System.exit(SpringApplication.exit(context, () -> code));
	}

}

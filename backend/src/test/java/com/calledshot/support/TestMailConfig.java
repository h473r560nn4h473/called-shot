package com.calledshot.support;

import java.util.concurrent.Executor;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;

/** 앱의 MailService를 테스트용 RecordingMailService로 바꿔 끼우고 @Async 메일 발송을 테스트 스레드에서 바로 실행한다. */
@TestConfiguration(proxyBeanMethods = false)
public class TestMailConfig {

	@Bean
	@Primary
	RecordingMailService recordingMailService() {
		return new RecordingMailService();
	}

	// 기본 비동기 실행기 대신 쓰여서 요청이 끝났을 때 메일이 이미 기록돼 있게 한다.
	@Bean(name = "taskExecutor")
	Executor taskExecutor() {
		return new SyncTaskExecutor();
	}

}

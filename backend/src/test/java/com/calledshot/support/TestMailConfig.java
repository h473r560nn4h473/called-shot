package com.calledshot.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** 앱의 MailService를 테스트용 RecordingMailService로 바꿔 끼운다. */
@TestConfiguration(proxyBeanMethods = false)
public class TestMailConfig {

	@Bean
	@Primary
	RecordingMailService recordingMailService() {
		return new RecordingMailService();
	}

}

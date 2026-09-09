package com.calledshot.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class LoggingMailServiceTest {

	@Test
	void writesMailToLog(CapturedOutput output) {
		new LoggingMailService().send("me@calledshot.test", "인증코드", "123456");

		assertThat(output).contains("me@calledshot.test").contains("인증코드").contains("123456");
	}

}

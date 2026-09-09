package com.calledshot.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;

/** SMTP 서버 설정이 있으면 실제 메일을 보내고 없으면(로컬) 로그로만 남기는 구현이 선택되는지 확인한다. */
class MailConfigTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withUserConfiguration(MailConfig.class);

	@Test
	void withoutSmtpHostLogsMail() {
		runner.run(context -> assertThat(context.getBean(MailService.class)).isInstanceOf(LoggingMailService.class));
	}

	@Test
	void withSmtpHostSendsRealMail() {
		runner.withPropertyValues("spring.mail.host=smtp.example.test")
				.withBean(JavaMailSender.class, () -> mock(JavaMailSender.class))
				.run(context -> assertThat(context.getBean(MailService.class)).isInstanceOf(SmtpMailService.class));
	}

}

package com.calledshot.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpMailServiceTest {

	@Test
	void sendsPlainTextMessage() {
		JavaMailSender sender = mock(JavaMailSender.class);
		MailService mailService = new SmtpMailService(sender, "no-reply@calledshot.test");

		mailService.send("me@calledshot.test", "제목", "본문");

		ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(sender).send(captor.capture());
		SimpleMailMessage message = captor.getValue();
		assertThat(message.getTo()).containsExactly("me@calledshot.test");
		assertThat(message.getFrom()).isEqualTo("no-reply@calledshot.test");
		assertThat(message.getSubject()).isEqualTo("제목");
		assertThat(message.getText()).isEqualTo("본문");
	}

}

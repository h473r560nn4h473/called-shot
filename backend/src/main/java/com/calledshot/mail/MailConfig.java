package com.calledshot.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/** spring.mail.host 가 설정돼 있으면(운영) 실제로 보내고 없으면(로컬) 로그로만 남긴다. */
@Configuration
public class MailConfig {

	@Bean
	@ConditionalOnProperty(prefix = "spring.mail", name = "host")
	public MailService smtpMailService(JavaMailSender mailSender, @Value("${app.mail.from:no-reply@localhost}") String from) {
		return new SmtpMailService(mailSender, from);
	}

	@Bean
	@ConditionalOnMissingBean(MailService.class)
	public MailService loggingMailService() {
		return new LoggingMailService();
	}

}

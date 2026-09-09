package com.calledshot.mail;

import lombok.extern.slf4j.Slf4j;

/** SMTP 설정이 없는 로컬 개발용. 메일을 보내는 대신 내용을 로그에 남겨 인증코드 등을 콘솔에서 확인할 수 있게 한다. */
@Slf4j
public class LoggingMailService implements MailService {

	@Override
	public void send(String to, String subject, String body) {
		log.info("[메일 발송 생략 - 로컬] 받는 사람: {}, 제목: {}\n{}", to, subject, body);
	}

}

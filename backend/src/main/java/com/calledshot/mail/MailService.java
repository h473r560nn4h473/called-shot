package com.calledshot.mail;

/**
 * 메일 보내기. 실제 발송(SmtpMailService)과 로컬 개발용 로그 출력(LoggingMailService) 중
 * 설정에 따라 하나가 쓰인다. 쓰는 쪽은 어느 구현인지 몰라도 된다.
 */
public interface MailService {

	void send(String to, String subject, String body);

}

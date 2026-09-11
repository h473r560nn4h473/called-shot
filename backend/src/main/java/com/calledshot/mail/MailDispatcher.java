package com.calledshot.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 메일을 별도 스레드에서 보낸다. 요청을 처리하는 쪽은 메일 발송(수백 ms~수 초)을 기다리지 않으므로
 * "메일을 보냈는가 안 보냈는가"가 응답 시간에 드러나지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MailDispatcher {

	private final MailService mailService;

	@Async
	public void dispatch(String to, String subject, String body) {
		try {
			mailService.send(to, subject, body);
		}
		catch (RuntimeException e) {
			// 별도 스레드라 호출한 쪽으로 예외가 전달되지 않으므로 여기서 기록한다.
			log.warn("메일 발송 실패: {}", e.getMessage());
		}
	}

}

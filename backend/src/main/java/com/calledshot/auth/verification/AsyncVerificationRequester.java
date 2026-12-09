package com.calledshot.auth.verification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 인증 요청을 별도 스레드에서 처리한다. 가입된 주소인지에 따라 하는 일(DB 조회·메일)이 달라도
 * 응답은 처리를 기다리지 않고 바로 나가므로 응답 시간으로 가입 여부를 짐작할 수 없다.
 * (@Async 는 다른 빈을 거쳐 호출해야 적용되므로 서비스와 나눠 둔다.)
 * 부르는 쪽은 먼저 {@link PendingVerificationRequests#tryAdd()} 로 자리를 맡고 처리가 끝나면 여기서 돌려준다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AsyncVerificationRequester {

	private final EmailVerificationService emailVerificationService;
	private final PendingVerificationRequests pendingRequests;

	@Async
	public void request(String email, VerificationPurpose purpose, String ticketHash, String clientKey) {
		try {
			emailVerificationService.request(email, purpose, ticketHash, clientKey);
		}
		catch (RuntimeException e) {
			// 별도 스레드라 호출한 쪽으로 예외가 전달되지 않으므로 여기서 기록한다.
			log.warn("인증 요청 처리 실패: {}", e.getMessage(), e);
		}
		finally {
			pendingRequests.finish();
		}
	}

}

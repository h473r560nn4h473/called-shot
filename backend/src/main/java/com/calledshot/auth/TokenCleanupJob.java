package com.calledshot.auth;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.calledshot.auth.verification.EmailVerificationRepository;

/**
 * 매일 새벽 4시 20분(서울)에 만료된 Refresh 토큰과 하루 지난 이메일 인증 기록을 지운다.
 * 인증 기록은 발송 한도(다시 요청 간격·지난 24시간 상한)를 세는 데 쓰이므로 하루는 남겨 둔다.
 */
@Component
@RequiredArgsConstructor
public class TokenCleanupJob {

	private final RefreshTokenRepository refreshTokenRepository;
	private final EmailVerificationRepository verificationRepository;
	private final Clock clock;

	@Scheduled(cron = "0 20 4 * * *", zone = "Asia/Seoul")
	public void run() {
		LocalDateTime now = LocalDateTime.now(clock);
		while (refreshTokenRepository.deleteExpired(now) > 0) {
			// 다음 묶음 처리
		}
		while (verificationRepository.deleteCreatedBefore(now.minusDays(1)) > 0) {
			// 다음 묶음 처리
		}
	}

}

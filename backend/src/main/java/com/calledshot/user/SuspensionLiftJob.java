package com.calledshot.user;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매시 5분에 정지 기한이 지난 회원을 다시 활동 상태로 돌린다.
 * 로그인할 때도 기한을 확인해 풀어 주지만 관리자 화면 등에 상태가 바로 맞게 보이도록 따로 정리한다.
 */
@Component
@RequiredArgsConstructor
public class SuspensionLiftJob {

	private final UserRepository userRepository;
	private final Clock clock;

	@Scheduled(cron = "0 5 * * * *", zone = "Asia/Seoul")
	public void run() {
		userRepository.liftExpiredSuspensions(LocalDateTime.now(clock));
	}

}

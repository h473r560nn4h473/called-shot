package com.calledshot.notification;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매일 새벽 4시 10분(서울)에 90일 지난 알림을 지운다. 한 번에 다 못 지우면 남은 것까지 이어서 지운다. */
@Component
@RequiredArgsConstructor
public class NotificationCleanupJob {

	private static final int KEEP_DAYS = 90;

	private final NotificationRepository notificationRepository;
	private final Clock clock;

	@Scheduled(cron = "0 10 4 * * *", zone = "Asia/Seoul")
	public void run() {
		LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(KEEP_DAYS);
		while (notificationRepository.deleteCreatedBefore(cutoff) > 0) {
			// 다음 묶음 처리
		}
	}

}

package com.calledshot.review;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매일 새벽 4시(서울)에 오래된 영수증을 지운다. 한 번에 다 못 지우면 남은 것까지 이어서 지운다. */
@Component
@RequiredArgsConstructor
public class ReceiptCleanupJob {

	private final ReviewReceiptCleaner cleaner;
	private final Clock clock;

	@Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
	public void run() {
		LocalDateTime now = LocalDateTime.now(clock);
		while (cleaner.deleteExpired(now) > 0) {
			// 다음 묶음 처리
		}
	}

}

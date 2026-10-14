package com.calledshot.pick;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매일 새벽 4시 40분(서울)에 180일 지난 계시 기록을 지운다. 계시 기록은 위치 이용 사실 확인 자료로 6개월 둔다. */
@Component
@RequiredArgsConstructor
public class PickLogCleanupJob {

	private static final int KEEP_DAYS = 180;

	private final PickLogRepository pickLogRepository;
	private final Clock clock;

	@Scheduled(cron = "0 40 4 * * *", zone = "Asia/Seoul")
	public void run() {
		LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(KEEP_DAYS);
		while (pickLogRepository.deleteCreatedBefore(cutoff) > 0) {
			// 다음 묶음 처리
		}
	}

}

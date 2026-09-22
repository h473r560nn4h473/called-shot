package com.calledshot.post;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매일 새벽 4시 30분(서울)에 글에 붙지 않은 오래된 게시글 이미지를 지운다. */
@Component
@RequiredArgsConstructor
public class PostImageCleanupJob {

	private final PostImageCleaner cleaner;
	private final Clock clock;

	@Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
	public void run() {
		LocalDateTime now = LocalDateTime.now(clock);
		while (cleaner.deleteUnattached(now) > 0) {
			// 다음 묶음 처리
		}
	}

}

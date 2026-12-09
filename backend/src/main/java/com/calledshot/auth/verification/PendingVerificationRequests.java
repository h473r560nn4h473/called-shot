package com.calledshot.auth.verification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicReference;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

/**
 * 처리를 기다리는 인증 요청 수를 묶는다. 인증 요청은 응답을 먼저 주고 비동기 실행기에서 처리하는데
 * 그 실행기의 대기열은 상한이 없어 아주 많은 IP 로 몰아치면 메모리가 찰 수 있다.
 * 같은 실행기를 알림·메일 보내기·소셜 연결 끊기도 같이 쓰므로 실행기 설정 대신 인증 요청만 여기서 센다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingVerificationRequests {

	/** 한 건은 1KB 안팎이고 일꾼 8개가 한 건을 수 ms 에 처리하므로 가득 차도 메모리 1MB·기다림 1초 안팎이다. */
	static final int MAX_PENDING = 1000;

	private final Semaphore slots = new Semaphore(MAX_PENDING);
	private final Clock clock;
	// 가득 찼다는 경고를 마지막으로 남긴 시각
	private final AtomicReference<LocalDateTime> busyWarnedAt = new AtomicReference<>();

	/** 자리가 있으면 한 건을 맡고 true. 가득 찼으면 false 이고 운영자가 알 수 있게 한 시간에 한 번 경고를 남긴다. */
	public boolean tryAdd() {
		if (slots.tryAcquire()) {
			return true;
		}
		LocalDateTime now = LocalDateTime.now(clock);
		LocalDateTime warnedAt = busyWarnedAt.get();
		if ((warnedAt == null || !now.isBefore(warnedAt.plusHours(1))) && busyWarnedAt.compareAndSet(warnedAt, now)) {
			log.warn("인증 요청 대기가 {}건이라 새 요청을 돌려보냅니다", MAX_PENDING);
		}
		return false;
	}

	/** 맡은 요청 하나의 처리가 끝났다(성공·실패 상관없이). */
	public void finish() {
		slots.release();
	}

}

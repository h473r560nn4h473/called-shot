package com.calledshot.image;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/**
 * 동시에 펼치는(디코딩하는) 이미지 수를 제한한다. 큰 사진 한 장을 펼치면 메모리를 수백 MB 쓰므로
 * 여러 장이 한꺼번에 들어오면 다른 서비스와 함께 쓰는 서버의 메모리가 바닥날 수 있다.
 * 자리가 날 때까지 잠시 기다리고 그래도 안 나면 "잠시 후 다시 시도"로 돌려보낸다.
 */
public class DecodeLimiter {

	private final Semaphore permits;
	private final Duration maxWait;

	public DecodeLimiter(int maxConcurrent, Duration maxWait) {
		this.permits = new Semaphore(maxConcurrent, true);
		this.maxWait = maxWait;
	}

	public <T> T run(Supplier<T> task) {
		acquire();
		try {
			return task.get();
		}
		finally {
			permits.release();
		}
	}

	private void acquire() {
		try {
			if (!permits.tryAcquire(maxWait.toMillis(), TimeUnit.MILLISECONDS)) {
				throw new BusinessException(ErrorCode.IMAGE_PROCESSING_BUSY);
			}
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new BusinessException(ErrorCode.IMAGE_PROCESSING_BUSY);
		}
	}

}

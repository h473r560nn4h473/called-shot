package com.calledshot.post;

import java.time.Clock;
import java.time.Duration;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * 같은 사람이 같은 글을 24시간 안에 다시 봐도 조회수가 늘지 않게 최근에 본 글과 보는 사람의 쌍을 메모리에 기억한다.
 * 서버를 다시 켜면 기억이 지워져 한 번 더 셀 수 있는데 조회수라 그 정도는 받아들인다.
 * 시간은 서비스 시계를 따르므로(테스트에서 시계를 넘기면 만료된다) 별도 타이머를 쓰지 않는다.
 */
@Component
public class PostViewCounter {

	static final Duration WINDOW = Duration.ofHours(24);
	private static final int MAX_ENTRIES = 200_000;

	private final Cache<String, Boolean> recentViews;

	public PostViewCounter(Clock clock) {
		this.recentViews = Caffeine.newBuilder()
				.expireAfterWrite(WINDOW)
				.maximumSize(MAX_ENTRIES)
				.ticker(() -> clock.millis() * 1_000_000L)
				.build();
	}

	/** viewerKey 가 이 글을 24시간 안에 처음 보는 것이면 true(이때만 조회수를 올린다). */
	public boolean isFirstView(Long postId, String viewerKey) {
		return recentViews.asMap().putIfAbsent(postId + ":" + viewerKey, Boolean.TRUE) == null;
	}

}

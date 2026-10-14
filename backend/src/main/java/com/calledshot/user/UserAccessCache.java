package com.calledshot.user;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * Access 토큰은 만료 전에 되돌릴 수 없으므로 요청마다 회원의 지금 상태와 권한을 확인한다.
 * 매번 DB 를 읽지 않도록 1분 동안 메모리에 담아 두고 정지·해제·탈퇴·권한 변경 때는 바로 비운다.
 * 비우는 곳이 빠져도 1분 뒤에는 DB 에서 다시 읽는다.
 */
@Component
public class UserAccessCache {

	private static final Duration TTL = Duration.ofMinutes(1);
	private static final int MAX_ENTRIES = 10_000;

	private final UserRepository userRepository;
	private final Clock clock;
	private final Cache<Long, UserAccess> cache = Caffeine.newBuilder()
			.expireAfterWrite(TTL)
			.maximumSize(MAX_ENTRIES)
			.build();

	public UserAccessCache(UserRepository userRepository, Clock clock) {
		this.userRepository = userRepository;
		this.clock = clock;
	}

	/** 지금 로그인을 인정할 수 있는 회원이면 그 회원의 지금 권한. 정지(기한 안)·탈퇴·없는 회원이면 빈 값. */
	public Optional<Role> activeRole(Long userId) {
		UserAccess access = access(userId);
		return access.isActiveAt(LocalDateTime.now(clock)) ? Optional.of(access.role()) : Optional.empty();
	}

	/** 지금 판의 약관에 동의했는가. 동의하지 않은 회원은 동의 화면과 소멸만 쓸 수 있다. */
	public boolean termsAgreed(Long userId) {
		return access(userId).termsAgreed();
	}

	private UserAccess access(Long userId) {
		return cache.get(userId, id -> userRepository.findById(id).map(UserAccess::of).orElse(UserAccess.MISSING));
	}

	/**
	 * 회원 상태나 권한을 바꾼 트랜잭션 안에서 부른다. 지금 비우고 커밋된 뒤에 한 번 더 비운다.
	 * 커밋 전에 다른 요청이 옛 상태를 다시 읽어 담아 둘 수 있기 때문이다.
	 */
	public void evict(Long userId) {
		cache.invalidate(userId);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					cache.invalidate(userId);
				}
			});
		}
	}

	/** 모두 비운다. 트랜잭션 안이면 evict 처럼 커밋된 뒤에 한 번 더 비운다. */
	public void clear() {
		cache.invalidateAll();
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					cache.invalidateAll();
				}
			});
		}
	}

}

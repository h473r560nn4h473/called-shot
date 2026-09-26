package com.calledshot.auth;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/**
	 * 아직 회전되지 않은 경우에만 회전 시각을 기록하고 바뀐 행 수(0 또는 1)를 돌려준다.
	 * 같은 토큰으로 동시에 들어온 요청 중 하나만 1을 받으므로 새 토큰이 두 번 나가지 않는다.
	 * 이 UPDATE는 JPA가 들고 있는 엔티티 값을 바꾸지 않으므로 실행 후 영속성 컨텍스트를 비워 낡은 값을 읽지 않게 한다.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE RefreshToken t SET t.rotatedAt = :now WHERE t.id = :id AND t.rotatedAt IS NULL")
	int markRotatedIfNotYet(Long id, LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("DELETE FROM RefreshToken t WHERE t.familyId = :familyId")
	void deleteByFamilyId(String familyId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("DELETE FROM RefreshToken t WHERE t.userId = :userId")
	void deleteByUserId(Long userId);

	/** 만료된 토큰을 한 번에 최대 1000개 지운다(지운 수를 돌려준다). */
	@Transactional
	@Modifying
	@Query(value = "DELETE FROM refresh_token WHERE expires_at < :now LIMIT 1000", nativeQuery = true)
	int deleteExpired(LocalDateTime now);

}

package com.calledshot.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("DELETE FROM RefreshToken t WHERE t.familyId = :familyId")
	void deleteByFamilyId(String familyId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("DELETE FROM RefreshToken t WHERE t.userId = :userId")
	void deleteByUserId(Long userId);

}

package com.calledshot.user;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

	Optional<User> findByEmail(String email);

	List<User> findByRole(Role role);

	List<User> findByEmailIn(Collection<String> emails);

	/** 회원 행을 잠그고 읽는다. 같은 회원에 대한 다른 변경은 이 트랜잭션이 끝날 때까지 기다린다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM User u WHERE u.id = :id")
	Optional<User> findByIdForUpdate(Long id);

	boolean existsByEmail(String email);

	boolean existsByNickname(String nickname);

	/** 정지 기한이 지난 회원을 활동 상태로 돌린다(기한이 없는 무기한 정지는 그대로). 바꾼 수를 돌려준다. */
	@Transactional
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE User u SET u.status = com.calledshot.user.UserStatus.ACTIVE, u.suspendedUntil = NULL,"
			+ " u.updatedAt = :now WHERE u.status = com.calledshot.user.UserStatus.SUSPENDED"
			+ " AND u.suspendedUntil <= :now")
	int liftExpiredSuspensions(LocalDateTime now);

}

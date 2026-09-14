package com.calledshot.user;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByEmail(String email);

	/** 회원 행을 잠그고 읽는다. 같은 회원에 대한 다른 변경은 이 트랜잭션이 끝날 때까지 기다린다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM User u WHERE u.id = :id")
	Optional<User> findByIdForUpdate(Long id);

	boolean existsByEmail(String email);

	boolean existsByNickname(String nickname);

}

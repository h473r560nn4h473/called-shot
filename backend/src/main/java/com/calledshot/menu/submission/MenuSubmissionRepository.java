package com.calledshot.menu.submission;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.global.entity.ApprovalStatus;

public interface MenuSubmissionRepository extends JpaRepository<MenuSubmission, Long> {

	/** 처리할 신청을 잠그고 읽는다. 관리자 둘이 같은 신청을 동시에 처리하지 못하게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT s FROM MenuSubmission s WHERE s.id = :id")
	Optional<MenuSubmission> findByIdForUpdate(Long id);

	/** 처리 대기열은 먼저 들어온 신청부터. */
	@EntityGraph(attributePaths = {"restaurant", "image"})
	Page<MenuSubmission> findByStatusOrderByIdAsc(ApprovalStatus status, Pageable pageable);

	@EntityGraph(attributePaths = {"restaurant", "image"})
	Page<MenuSubmission> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

}

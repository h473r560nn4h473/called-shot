package com.calledshot.storereport;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.global.entity.ApprovalStatus;

public interface StoreReportRepository extends JpaRepository<StoreReport, Long> {

	/** 회원의 취소와 관리자 처리가 겹치지 않도록 행을 잠그고 읽는다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM StoreReport r WHERE r.id = :id")
	Optional<StoreReport> findByIdForUpdate(Long id);

	long countByUserIdAndStatus(Long userId, ApprovalStatus status);

	boolean existsByUserIdAndRestaurantIdAndStatus(Long userId, Long restaurantId, ApprovalStatus status);

	@EntityGraph(attributePaths = "restaurant")
	Page<StoreReport> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

}

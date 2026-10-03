package com.calledshot.storereport;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.image.Image;

public interface StoreReportRepository extends JpaRepository<StoreReport, Long> {

	/** 회원의 취소와 관리자 처리가 겹치지 않도록 행을 잠그고 읽는다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM StoreReport r WHERE r.id = :id")
	Optional<StoreReport> findByIdForUpdate(Long id);

	long countByUserIdAndStatus(Long userId, ApprovalStatus status);

	boolean existsByUserIdAndRestaurantIdAndStatus(Long userId, Long restaurantId, ApprovalStatus status);

	@EntityGraph(attributePaths = "restaurant")
	Page<StoreReport> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

	@EntityGraph(attributePaths = "restaurant")
	Page<StoreReport> findByStatusOrderByIdAsc(ApprovalStatus status, Pageable pageable);

	@EntityGraph(attributePaths = "restaurant")
	Page<StoreReport> findByStatusAndTypeOrderByIdAsc(ApprovalStatus status, StoreReportType type, Pageable pageable);

	/**
	 * 제보 id 와 가게 id. 승인된 새 가게·정보 수정 제보처럼 알림에서 가게로 보낼 수 있는 것만(숨긴 가게는 뺀다).
	 */
	@Query("""
			SELECT r.id, r.restaurant.id FROM StoreReport r
			WHERE r.id IN :ids AND r.type IN (com.calledshot.storereport.StoreReportType.NEW,
			                                  com.calledshot.storereport.StoreReportType.UPDATE)
			  AND r.restaurant.hidden = false
			""")
	List<Object[]> findShownRestaurantIdsByIdIn(Collection<Long> ids);

	/** 처리(승인·반려) 시각이 before 보다 이른 제보의 증거 사진. */
	@Query("""
			SELECT i FROM Image i
			WHERE i.purpose = com.calledshot.image.ImagePurpose.STORE_EVIDENCE
			  AND i.targetId IN (SELECT r.id FROM StoreReport r WHERE r.status IN :statuses AND r.reviewedAt < :before)
			ORDER BY i.id
			""")
	List<Image> findEvidenceReviewedBefore(Collection<ApprovalStatus> statuses, LocalDateTime before,
			Pageable pageable);

}

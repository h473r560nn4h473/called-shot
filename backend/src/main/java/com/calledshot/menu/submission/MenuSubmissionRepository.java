package com.calledshot.menu.submission;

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

public interface MenuSubmissionRepository extends JpaRepository<MenuSubmission, Long> {

	/** 처리할 신청을 잠그고 읽는다. 관리자 둘이 같은 신청을 동시에 처리하지 못하게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT s FROM MenuSubmission s WHERE s.id = :id")
	Optional<MenuSubmission> findByIdForUpdate(Long id);

	/** 신청이 속한 가게 id 만 읽는다(엔티티를 올리지 않는다). 신청의 가게는 바뀌지 않는다. */
	@Query("SELECT s.restaurant.id FROM MenuSubmission s WHERE s.id = :id")
	Optional<Long> findRestaurantIdById(Long id);

	long countByUserIdAndStatus(Long userId, ApprovalStatus status);

	/** 사진이 남아 있는 처리된 신청을 최근 승인 순으로. 메뉴판 사진은 이 중 첫 번째만 공개하고 두 번째까지 보관한다. */
	@Query("SELECT s FROM MenuSubmission s JOIN FETCH s.image"
			+ " WHERE s.restaurant.id = :restaurantId AND s.status = :status"
			+ " ORDER BY s.reviewedAt DESC, s.id DESC")
	List<MenuSubmission> findWithPhoto(Long restaurantId, ApprovalStatus status);

	/** 처리 대기열은 먼저 들어온 신청부터. */
	@EntityGraph(attributePaths = {"restaurant", "image"})
	Page<MenuSubmission> findByStatusOrderByIdAsc(ApprovalStatus status, Pageable pageable);

	@EntityGraph(attributePaths = {"restaurant", "image"})
	Page<MenuSubmission> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

}

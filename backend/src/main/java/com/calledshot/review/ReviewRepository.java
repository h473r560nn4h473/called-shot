package com.calledshot.review;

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

/**
 * 목록 조회는 작성자·프로필 사진·가게를 한 번에 함께 읽는다(@EntityGraph). 먹은 메뉴는 여러 개라 페이지 쿼리에 같이 붙이면
 * 페이지 처리가 메모리에서 일어나므로 따로 묶어 읽게 둔다(hibernate.default_batch_fetch_size).
 */
public interface ReviewRepository extends JpaRepository<Review, Long> {

	/** 리뷰 행을 잠그고 읽는다. 관리자 처리와 작성자 수정·삭제가 서로의 변경을 덮어쓰지 않게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Review r WHERE r.id = :id")
	Optional<Review> findByIdForUpdate(Long id);

	/** 처리(승인·반려)된 지 오래돼 영수증을 지울 리뷰들. */
	@Query("SELECT r FROM Review r JOIN FETCH r.receipt"
			+ " WHERE r.status IN :statuses AND r.reviewedAt < :cutoff ORDER BY r.id")
	List<Review> findWithReceiptReviewedBefore(Collection<ApprovalStatus> statuses, LocalDateTime cutoff,
			Pageable pageable);

	/** 관리자 처리 대기열은 먼저 들어온 리뷰부터. */
	@EntityGraph(attributePaths = {"author", "author.profileImage", "restaurant"})
	Page<Review> findByStatusAndDeletedAtIsNullOrderByIdAsc(ApprovalStatus status, Pageable pageable);

	@EntityGraph(attributePaths = {"author", "author.profileImage", "restaurant"})
	Page<Review> findByRestaurantIdAndStatusAndHiddenFalseAndDeletedAtIsNullOrderByIdDesc(Long restaurantId,
			ApprovalStatus status, Pageable pageable);

	@EntityGraph(attributePaths = {"author", "author.profileImage", "restaurant"})
	@Query(value = "SELECT r FROM Review r WHERE r.restaurant.id = :restaurantId AND r.status = :status"
			+ " AND r.hidden = false AND r.deletedAt IS NULL ORDER BY (r.upCount - r.downCount) DESC, r.id DESC",
			countQuery = "SELECT COUNT(r) FROM Review r WHERE r.restaurant.id = :restaurantId AND r.status = :status"
					+ " AND r.hidden = false AND r.deletedAt IS NULL")
	Page<Review> findPublicByRecommendation(Long restaurantId, ApprovalStatus status, Pageable pageable);

	/** 평균 별점은 공개 목록과 같은 조건(승인됐고 숨김·삭제 아님)의 리뷰로 매번 계산한다. */
	@Query("SELECT new com.calledshot.review.RatingSummary(AVG(r.rating), COUNT(r)) FROM Review r"
			+ " WHERE r.restaurant.id = :restaurantId AND r.status = :status"
			+ " AND r.hidden = false AND r.deletedAt IS NULL")
	RatingSummary ratingOf(Long restaurantId, ApprovalStatus status);

	/** 내 리뷰는 승인 대기·반려를 포함해 지우지 않은 것 모두. */
	@EntityGraph(attributePaths = {"author", "author.profileImage", "restaurant"})
	Page<Review> findByAuthorIdAndDeletedAtIsNullOrderByIdDesc(Long authorId, Pageable pageable);

}

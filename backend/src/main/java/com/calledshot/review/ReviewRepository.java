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
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.global.entity.ApprovalStatus;

/**
 * 목록 조회는 작성자·프로필 사진·가게를 한 번에 함께 읽는다(@EntityGraph). 먹은 메뉴는 여러 개라 페이지 쿼리에 같이 붙이면
 * 페이지 처리가 메모리에서 일어나므로 따로 묶어 읽게 둔다(hibernate.default_batch_fetch_size).
 */
public interface ReviewRepository extends JpaRepository<Review, Long> {

	long countByAuthorIdAndStatusAndDeletedAtIsNull(Long authorId, ApprovalStatus status);

	/** 리뷰 id 와 가게 id 의 쌍. 알림을 눌렀을 때 갈 가게를 찾는다. */
	@Query("SELECT r.id, r.restaurant.id FROM Review r WHERE r.id IN :ids")
	List<Object[]> findRestaurantIdsByIdIn(Collection<Long> ids);

	/** 리뷰 행을 잠그고 읽는다. 관리자 처리와 작성자 수정·삭제가 서로의 변경을 덮어쓰지 않게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Review r WHERE r.id = :id")
	Optional<Review> findByIdForUpdate(Long id);

	/** 처리(승인·반려)된 지 오래돼 영수증을 지울 후보. 실제로 지우기 전에 행을 잠그고 다시 확인한다. */
	@Query("SELECT r.id FROM Review r"
			+ " WHERE r.status IN :statuses AND r.reviewedAt < :cutoff AND r.receipt IS NOT NULL ORDER BY r.id")
	List<Long> findIdsWithReceiptReviewedBefore(Collection<ApprovalStatus> statuses, LocalDateTime cutoff,
			Pageable pageable);

	/** 작성자의 리뷰 중 아직 공개되지 않은 것(승인 대기·반려). 탈퇴할 때 정리한다. */
	@Query("SELECT r.id FROM Review r WHERE r.author.id = :authorId AND r.status IN :statuses"
			+ " AND r.deletedAt IS NULL")
	List<Long> findIdsByAuthorAndStatusIn(Long authorId, Collection<ApprovalStatus> statuses);

	/*
	 * 아래 세 쿼리는 엔티티를 거치지 않고 해당 컬럼만 바꾼다. 엔티티를 바꾸면 행 전체가 다시 쓰이고
	 * 수정 시각(updated_at = "작성자가 고친 시각")까지 바뀌기 때문이다. 부르기 전에 리뷰 행을 잠가 둔다.
	 * 실행 뒤에는 영속성 컨텍스트를 비워 이미 읽어 둔 리뷰의 옛 값이 다시 쓰이거나 읽히지 않게 한다.
	 */

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Review r SET r.upCount = r.upCount + :upDelta, r.downCount = r.downCount + :downDelta"
			+ " WHERE r.id = :id")
	int addVotes(Long id, int upDelta, int downDelta);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Review r SET r.commentCount = r.commentCount + :delta WHERE r.id = :id")
	int addComments(Long id, int delta);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Review r SET r.receipt = NULL WHERE r.id = :id")
	int detachReceipt(Long id);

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

	/** 숨김 표시만 바꾼다(수정 시각은 그대로). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Review r SET r.hidden = :hidden WHERE r.id = :id")
	int setHidden(Long id, boolean hidden);

	/** 관리자 목록: 숨긴 것(지우지 않은 것만). */
	Page<Review> findByHiddenTrueAndDeletedAtIsNull(Pageable pageable);

	/** 관리자 목록: 지운 것. */
	Page<Review> findByDeletedAtIsNotNull(Pageable pageable);

}

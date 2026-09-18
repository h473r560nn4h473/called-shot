package com.calledshot.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.global.entity.ApprovalStatus;

/**
 * 목록 조회는 작성자·프로필 사진·가게를 한 번에 함께 읽는다(@EntityGraph). 먹은 메뉴는 여러 개라 페이지 쿼리에 같이 붙이면
 * 페이지 처리가 메모리에서 일어나므로 따로 묶어 읽게 둔다(hibernate.default_batch_fetch_size).
 */
public interface ReviewRepository extends JpaRepository<Review, Long> {

	@EntityGraph(attributePaths = {"author", "author.profileImage", "restaurant"})
	Page<Review> findByRestaurantIdAndStatusAndHiddenFalseAndDeletedAtIsNullOrderByIdDesc(Long restaurantId,
			ApprovalStatus status, Pageable pageable);

	/** 평균 별점은 공개 목록과 같은 조건(승인됐고 숨김·삭제 아님)의 리뷰로 매번 계산한다. */
	@Query("SELECT new com.calledshot.review.RatingSummary(AVG(r.rating), COUNT(r)) FROM Review r"
			+ " WHERE r.restaurant.id = :restaurantId AND r.status = :status"
			+ " AND r.hidden = false AND r.deletedAt IS NULL")
	RatingSummary ratingOf(Long restaurantId, ApprovalStatus status);

	/** 내 리뷰는 승인 대기·반려를 포함해 지우지 않은 것 모두. */
	@EntityGraph(attributePaths = {"author", "author.profileImage", "restaurant"})
	Page<Review> findByAuthorIdAndDeletedAtIsNullOrderByIdDesc(Long authorId, Pageable pageable);

}

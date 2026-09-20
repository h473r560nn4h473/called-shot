package com.calledshot.review;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.hibernate.Hibernate;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.image.Image;
import com.calledshot.image.ImageService;

/**
 * 영수증은 방문 확인에만 쓰므로 관리자가 처리(승인·반려)하고 30일이 지나면 지운다.
 * 반려된 리뷰를 그 뒤에 다시 내려면 새 영수증이 필요하다. 대기 중인 리뷰의 영수증은 건드리지 않는다.
 *
 * <p>작성자가 같은 순간 리뷰를 다시 낼 수 있으므로 후보를 고른 뒤 한 건씩 리뷰 행을 잠그고 조건을 다시 확인한다.
 * 영수증 연결만 끊는 쿼리를 써서 리뷰의 다른 값(내용·상태·수정 시각)은 건드리지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewReceiptCleaner {

	static final int KEEP_DAYS = 30;
	private static final int BATCH_SIZE = 100;
	private static final Set<ApprovalStatus> PROCESSED = EnumSet.of(ApprovalStatus.APPROVED, ApprovalStatus.REJECTED);

	private final ReviewRepository reviewRepository;
	private final ImageService imageService;

	/** now 기준 30일 넘게 지난 영수증을 지우고 지운 개수를 돌려준다. 한 번에 최대 100건씩 처리한다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public int deleteExpired(LocalDateTime now) {
		LocalDateTime cutoff = now.minusDays(KEEP_DAYS);
		int deleted = 0;
		for (Long id : reviewRepository.findIdsWithReceiptReviewedBefore(PROCESSED, cutoff,
				PageRequest.of(0, BATCH_SIZE))) {
			Review review = reviewRepository.findByIdForUpdate(id).orElse(null);
			if (review == null || !isExpired(review, cutoff)) {
				continue;
			}
			// 연결을 끊는 쿼리가 영속성 컨텍스트를 비우므로 그 전에 영수증 정보를 실제로 읽어 둔다.
			Image receipt = (Image) Hibernate.unproxy(review.getReceipt());
			reviewRepository.detachReceipt(id);
			imageService.delete(receipt);
			deleted++;
		}
		if (deleted > 0) {
			log.info("오래된 영수증 {}건 삭제", deleted);
		}
		return deleted;
	}

	/** 잠근 뒤 다시 확인: 그 사이 다시 제출됐거나(대기 상태이고 처리 시각 없음) 영수증이 바뀌었으면 건너뛴다. */
	private static boolean isExpired(Review review, LocalDateTime cutoff) {
		return review.getReceipt() != null && PROCESSED.contains(review.getStatus())
				&& review.getReviewedAt() != null && review.getReviewedAt().isBefore(cutoff);
	}

}

package com.calledshot.review;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.image.Image;
import com.calledshot.image.ImageService;

/**
 * 영수증은 방문 확인에만 쓰므로 관리자가 처리(승인·반려)하고 30일이 지나면 지운다.
 * 반려된 리뷰를 그 뒤에 다시 내려면 새 영수증이 필요하다. 대기 중인 리뷰의 영수증은 건드리지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewReceiptCleaner {

	static final int KEEP_DAYS = 30;
	private static final int BATCH_SIZE = 100;

	private final ReviewRepository reviewRepository;
	private final ImageService imageService;

	/** now 기준 30일 넘게 지난 영수증을 지우고 지운 개수를 돌려준다. 한 번에 최대 100건씩 처리한다. */
	@Transactional
	public int deleteExpired(LocalDateTime now) {
		List<Review> expired = reviewRepository.findWithReceiptReviewedBefore(
				EnumSet.of(ApprovalStatus.APPROVED, ApprovalStatus.REJECTED), now.minusDays(KEEP_DAYS),
				PageRequest.of(0, BATCH_SIZE));
		for (Review review : expired) {
			Image receipt = review.getReceipt();
			review.detachReceipt();
			imageService.delete(receipt);
		}
		if (!expired.isEmpty()) {
			log.info("오래된 영수증 {}건 삭제", expired.size());
		}
		return expired.size();
	}

}

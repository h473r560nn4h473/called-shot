package com.calledshot.review;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImageService;
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.review.dto.AdminReviewResponse;
import com.calledshot.review.dto.ReviewResponse;

/**
 * 관리자의 리뷰 처리. 영수증의 가게 이름·방문일을 보고 승인하거나 사유와 함께 반려한다.
 * 리뷰 행을 잠그고 처리하므로 작성자의 수정·삭제와 겹쳐도 서로의 변경을 덮어쓰지 않는다.
 * 잠근 뒤 최신 상태를 읽어야 하므로 READ COMMITTED 로 둔다.
 */
@Service
@RequiredArgsConstructor
public class ReviewApprovalService {

	private final ReviewRepository reviewRepository;
	private final ReviewResponses reviewResponses;
	private final ImageService imageService;
	private final ApplicationEventPublisher events;
	private final AdminActionLogger actionLogger;
	private final Clock clock;

	/** 영수증 사진(파일 내용과 형식). 처리 후 30일이 지나 지워졌으면 404. */
	public record Receipt(byte[] bytes, String contentType) {
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminReviewResponse> queue(ApprovalStatus status, Pageable pageable) {
		return reviewResponses.page(reviewRepository.findByStatusAndDeletedAtIsNullOrderByIdAsc(status, pageable),
				null, AdminReviewResponse::of);
	}

	@Transactional(readOnly = true)
	public Receipt receipt(Long reviewId) {
		Image receipt = reviewRepository.findById(reviewId)
				.map(Review::getReceipt)
				.orElseThrow(() -> new BusinessException(ErrorCode.RECEIPT_NOT_FOUND));
		return new Receipt(imageService.read(receipt), receipt.getContentType());
	}

	/** seenUpdatedAt: 관리자가 본 리뷰의 수정 시각. 영수증이 없는 리뷰는 승인할 수 없다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReviewResponse approve(Long adminId, Long reviewId, LocalDateTime seenUpdatedAt) {
		Review review = pendingReview(reviewId, seenUpdatedAt);
		if (review.getReceipt() == null) {
			throw new BusinessException(ErrorCode.CANNOT_APPROVE_WITHOUT_RECEIPT);
		}
		review.approve(adminId, LocalDateTime.now(clock));
		actionLogger.log(adminId, AdminAction.APPROVE_REVIEW, AdminTargetType.REVIEW, reviewId, null);
		notifyAuthor(review, NotificationType.REVIEW_APPROVED);
		return reviewResponses.of(review);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReviewResponse reject(Long adminId, Long reviewId, String reason, LocalDateTime seenUpdatedAt) {
		Review review = pendingReview(reviewId, seenUpdatedAt);
		review.reject(adminId, reason.strip(), LocalDateTime.now(clock));
		actionLogger.log(adminId, AdminAction.REJECT_REVIEW, AdminTargetType.REVIEW, reviewId, reason.strip());
		notifyAuthor(review, NotificationType.REVIEW_REJECTED);
		return reviewResponses.of(review);
	}

	private void notifyAuthor(Review review, NotificationType type) {
		events.publishEvent(NotificationRequested.to(review.getAuthor().getId(), type, NotificationTargetType.REVIEW,
				review.getId(), null));
	}

	/** 대기 중이고 관리자가 본 뒤로 작성자가 고치지 않은 리뷰(고쳤으면 다시 보고 처리해야 한다). */
	private Review pendingReview(Long reviewId, LocalDateTime seenUpdatedAt) {
		Review review = reviewRepository.findByIdForUpdate(reviewId)
				.filter(found -> !found.isDeleted())
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		if (!review.isPending()) {
			throw new BusinessException(ErrorCode.REVIEW_NOT_PENDING);
		}
		if (!review.getUpdatedAt().equals(seenUpdatedAt)) {
			throw new BusinessException(ErrorCode.REVIEW_CHANGED);
		}
		return review;
	}

}

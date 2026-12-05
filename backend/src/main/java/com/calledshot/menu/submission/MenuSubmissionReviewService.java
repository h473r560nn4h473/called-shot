package com.calledshot.menu.submission;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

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
import com.calledshot.menu.MenuService;
import com.calledshot.menu.submission.dto.AdminMenuSubmissionResponse;
import com.calledshot.menu.submission.dto.MenuSubmissionResponse;
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.restaurant.RestaurantRepository;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/** 관리자의 메뉴 신청 처리. 사진을 보고 메뉴별로 승인·반려한다. */
@Service
@RequiredArgsConstructor
public class MenuSubmissionReviewService {

	private static final int KEPT_PHOTOS = 2;

	private final MenuSubmissionRepository submissionRepository;
	private final MenuService menuService;
	private final RestaurantRepository restaurantRepository;
	private final ImageService imageService;
	private final UserRepository userRepository;
	private final ApplicationEventPublisher events;
	private final AdminActionLogger actionLogger;
	private final Clock clock;

	@Transactional(readOnly = true)
	public PageResponse<AdminMenuSubmissionResponse> queue(ApprovalStatus status, Pageable pageable) {
		var page = submissionRepository.findByStatusOrderByIdAsc(status, pageable);
		Map<Long, String> nicknames = userRepository
				.findAllById(page.getContent().stream().map(MenuSubmission::getUserId).distinct().toList()).stream()
				.collect(Collectors.toMap(User::getId, User::getNickname));
		return PageResponse.of(page, submission -> AdminMenuSubmissionResponse.of(submission,
				nicknames.get(submission.getUserId())));
	}

	/**
	 * approvedItemIds 에 든 메뉴는 승인하고 나머지는 반려. 반려가 하나라도 있으면 사유가 필요하다.
	 * 신청 행을 잠그고 처리하므로 같은 신청을 동시에 처리해도 한 번만 반영된다. 잠근 뒤 최신 상태를 읽도록 READ COMMITTED 로 둔다.
	 * 같은 가게의 승인과 사진 내리기는 가게 행 잠금으로 차례로 처리한다(lockWithRestaurant).
	 * 모두 반려하면 공개될 일이 없는 사진이므로 지운다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MenuSubmissionResponse review(Long adminId, Long submissionId, List<Long> approvedItemIds,
			String rejectReason) {
		MenuSubmission submission = lockWithRestaurant(submissionId);
		if (!submission.isPending()) {
			throw new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_PENDING);
		}
		Map<Long, MenuSubmissionItem> items = submission.getItems().stream()
				.collect(Collectors.toMap(MenuSubmissionItem::getId, Function.identity()));
		Set<Long> approved = new HashSet<>(approvedItemIds);
		if (!items.keySet().containsAll(approved)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "이 신청에 없는 메뉴입니다.");
		}
		boolean anyRejected = approved.size() < items.size();
		String reason = rejectReason == null ? null : rejectReason.strip();
		if (anyRejected && (reason == null || reason.isEmpty())) {
			throw new BusinessException(ErrorCode.REJECT_REASON_REQUIRED);
		}

		for (MenuSubmissionItem item : submission.getItems()) {
			if (approved.contains(item.getId())) {
				item.approve(menuService.applyApproved(adminId, submission.getRestaurant(), item.getName(),
						item.getPrice(), submission.getUserId()).getId());
			}
			else {
				item.reject();
			}
		}
		submission.complete(!approved.isEmpty(), anyRejected ? reason : null, adminId, LocalDateTime.now(clock));
		actionLogger.log(adminId,
				approved.isEmpty() ? AdminAction.REJECT_MENU_SUBMISSION : AdminAction.APPROVE_MENU_SUBMISSION,
				AdminTargetType.MENU_SUBMISSION, submissionId, anyRejected ? reason : null);
		events.publishEvent(NotificationRequested.to(submission.getUserId(),
				approved.isEmpty() ? NotificationType.MENU_REJECTED : NotificationType.MENU_APPROVED,
				NotificationTargetType.MENU_SUBMISSION, submission.getId(), null));
		if (approved.isEmpty()) {
			removePhoto(submission);
		}
		else {
			pruneOldPhotos(submission.getRestaurant().getId());
		}
		return MenuSubmissionResponse.from(submission);
	}

	/**
	 * 최신 메뉴판 사진에 문제가 있을 때 관리자가 내린다. 직전 사진이 다시 보이고 메뉴는 그대로 둔다.
	 * 공개된 적 있는(승인된) 신청의 사진만 내린다. 처리 전 신청은 반려하면 된다.
	 * 이미 내려졌거나 정리된 사진이면 아무것도 하지 않고 조치 기록도 남기지 않는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void removePhoto(Long adminId, Long submissionId) {
		MenuSubmission submission = lockWithRestaurant(submissionId);
		if (submission.getStatus() != ApprovalStatus.APPROVED) {
			throw new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_APPROVED);
		}
		if (removePhoto(submission)) {
			actionLogger.log(adminId, AdminAction.REMOVE_MENU_PHOTO, AdminTargetType.MENU_SUBMISSION, submissionId,
					null);
		}
	}

	/**
	 * 가게 행을 먼저 잠그고 신청 행을 잠가 읽는다. 승인은 같은 가게의 옛 메뉴판 사진을 정리하므로 같은 가게의 승인·사진 내리기가
	 * 겹치면 같은 사진을 두 번 지우거나 새 메뉴를 서로 다른 순서로 만들다 교착에 빠진다. 가게 행 잠금으로 이들을 차례로 처리하고
	 * 모두 가게 → 신청 순서로 잠가 서로를 기다리는 고리가 생기지 않게 한다.
	 * 가게 id 는 바뀌지 않으므로 잠그기 전에 읽어도 되고 신청 엔티티는 잠근 뒤에 처음 읽어 최신 상태를 본다.
	 */
	private MenuSubmission lockWithRestaurant(Long submissionId) {
		Long restaurantId = submissionRepository.findRestaurantIdById(submissionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_FOUND));
		restaurantRepository.findByIdForUpdate(restaurantId);
		return submissionRepository.findByIdForUpdate(submissionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_FOUND));
	}

	/**
	 * 가게마다 메뉴판 사진은 최신(공개)과 직전(되돌리기용) 두 장만 둔다. 더 오래된 사진은 보여 줄 일이 없어 지운다.
	 * 신청 기록과 메뉴는 남긴다.
	 */
	private void pruneOldPhotos(Long restaurantId) {
		submissionRepository.findWithPhoto(restaurantId, ApprovalStatus.APPROVED).stream()
				.skip(KEPT_PHOTOS)
				.forEach(this::removePhoto);
	}

	/** 사진을 떼고 지운다. 지운 사진이 있었으면 true. */
	private boolean removePhoto(MenuSubmission submission) {
		Image image = submission.getImage();
		if (image == null) {
			return false;
		}
		submission.detachImage();
		imageService.delete(image);
		return true;
	}

}

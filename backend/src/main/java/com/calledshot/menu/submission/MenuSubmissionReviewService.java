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

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImageService;
import com.calledshot.menu.MenuService;
import com.calledshot.menu.submission.dto.AdminMenuSubmissionResponse;
import com.calledshot.menu.submission.dto.MenuSubmissionResponse;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/** 관리자의 메뉴 신청 처리. 사진을 보고 메뉴별로 승인·반려한다. */
@Service
@RequiredArgsConstructor
public class MenuSubmissionReviewService {

	private final MenuSubmissionRepository submissionRepository;
	private final MenuService menuService;
	private final ImageService imageService;
	private final UserRepository userRepository;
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
	 * 모두 반려하면 공개될 일이 없는 사진이므로 지운다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MenuSubmissionResponse review(Long adminId, Long submissionId, List<Long> approvedItemIds,
			String rejectReason) {
		MenuSubmission submission = submissionRepository.findByIdForUpdate(submissionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_FOUND));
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
				item.approve(menuService.applyApproved(submission.getRestaurant(), item.getName(), item.getPrice(),
						submission.getUserId()).getId());
			}
			else {
				item.reject();
			}
		}
		submission.complete(!approved.isEmpty(), anyRejected ? reason : null, adminId, LocalDateTime.now(clock));
		if (approved.isEmpty()) {
			removePhoto(submission);
		}
		return MenuSubmissionResponse.from(submission);
	}

	private void removePhoto(MenuSubmission submission) {
		Image image = submission.getImage();
		if (image != null) {
			submission.detachImage();
			imageService.delete(image);
		}
	}

}

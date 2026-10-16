package com.calledshot.menu.submission;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageService;
import com.calledshot.image.ProcessedImage;
import com.calledshot.menu.MenuDraft;
import com.calledshot.menu.MenuNames;
import com.calledshot.menu.submission.dto.MenuItemRequest;
import com.calledshot.menu.submission.dto.MenuSubmissionResponse;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantRepository;
import com.calledshot.user.UserRepository;

/** 회원의 메뉴 신청. 신청자는 관리자가 처리하기 전(PENDING)에만 메뉴를 고치거나 신청을 취소할 수 있다. */
@Service
@RequiredArgsConstructor
public class MenuSubmissionService {

	/** 메뉴판 글씨가 읽히도록 일반 사진과 같은 크기(긴 변 1600px)로 저장한다. */
	static final int MENU_BOARD_MAX_EDGE = 1600;
	static final int MAX_PENDING = 5;

	private final MenuSubmissionRepository submissionRepository;
	private final RestaurantRepository restaurantRepository;
	private final UserRepository userRepository;
	private final ImageService imageService;
	private final TransactionTemplate transactionTemplate;

	/**
	 * 회원당 처리 전 신청은 MAX_PENDING 개까지(관리자가 처리할 수 있는 만큼만 두고 사진이 쌓여 디스크를 채우지 않게).
	 * 같은 회원의 신청이 동시에 들어와도 한도를 넘지 않도록 회원 행을 잠그고 센다.
	 * 메뉴판 사진은 DB 연결을 잡지 않도록 트랜잭션 밖에서 처리한다. 그 전에 검사를 마쳐 한도를 넘은 신청으로
	 * 사진을 펼치지 않고 저장하는 트랜잭션에서 잠근 채 다시 검사한다.
	 */
	public MenuSubmissionResponse submit(Long userId, Long restaurantId, MultipartFile photo,
			List<MenuItemRequest> items) {
		TransactionTemplate readCommitted = new TransactionTemplate(transactionTemplate.getTransactionManager());
		readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
		readCommitted.executeWithoutResult(status -> checkSubmit(userId, restaurantId, items));
		ProcessedImage prepared = imageService.prepare(photo, MENU_BOARD_MAX_EDGE);
		return readCommitted.execute(status -> {
			SubmitTarget target = checkSubmit(userId, restaurantId, items);
			Image image = imageService.store(prepared, ImagePurpose.MENU_BOARD, userId);
			MenuSubmission submission = submissionRepository.save(
					MenuSubmission.submit(target.restaurant(), userId, image, target.drafts()));
			image.attachTo(submission.getId());
			return MenuSubmissionResponse.from(submission);
		});
	}

	private record SubmitTarget(Restaurant restaurant, List<MenuDraft> drafts) {
	}

	private SubmitTarget checkSubmit(Long userId, Long restaurantId, List<MenuItemRequest> items) {
		Restaurant restaurant = restaurantRepository.findById(restaurantId)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		// 편의점은 상품이 너무 많아 메뉴를 받지 않고 뽑기에서 흔한 상품 종류를 대신 보여 준다.
		if (restaurant.getFoodGroup() == FoodGroup.CONVENIENCE) {
			throw new BusinessException(ErrorCode.NO_MENUS_FOR_CONVENIENCE);
		}
		userRepository.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (submissionRepository.countByUserIdAndStatus(userId, ApprovalStatus.PENDING) >= MAX_PENDING) {
			throw new BusinessException(ErrorCode.TOO_MANY_PENDING_SUBMISSIONS);
		}
		return new SubmitTarget(restaurant, toDrafts(items));
	}

	@Transactional(readOnly = true)
	public PageResponse<MenuSubmissionResponse> mySubmissions(Long userId, Pageable pageable) {
		return PageResponse.of(submissionRepository.findByUserIdOrderByIdDesc(userId, pageable),
				MenuSubmissionResponse::from);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MenuSubmissionResponse replaceItems(Long userId, Long submissionId, List<MenuItemRequest> items) {
		MenuSubmission submission = pendingOwnedBy(userId, submissionId);
		submission.replaceItems(toDrafts(items));
		return MenuSubmissionResponse.from(submission);
	}

	/** 처리 전 신청을 취소한다. 공개된 적 없는 신청이라 기록을 남기지 않고 사진과 함께 지운다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void cancel(Long userId, Long submissionId) {
		MenuSubmission submission = pendingOwnedBy(userId, submissionId);
		Image image = submission.getImage();
		submissionRepository.delete(submission);
		if (image != null) {
			imageService.delete(image);
		}
	}

	/**
	 * 관리자 처리와 겹치지 않도록 신청 행을 잠그고 읽는다(관리자 처리도 같은 행을 잠근다). 먼저 잠근 쪽이 끝난 뒤
	 * 최신 상태를 다시 읽어야 "이미 처리됨"을 알 수 있으므로 부르는 쪽 트랜잭션은 READ COMMITTED 다.
	 */
	private MenuSubmission pendingOwnedBy(Long userId, Long submissionId) {
		MenuSubmission submission = submissionRepository.findByIdForUpdate(submissionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_FOUND));
		if (!submission.isSubmittedBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		if (!submission.isPending()) {
			throw new BusinessException(ErrorCode.MENU_SUBMISSION_NOT_PENDING);
		}
		return submission;
	}

	/** 이름을 다듬고 한 신청 안에 같은 메뉴가 두 번 있으면 거절한다. */
	private List<MenuDraft> toDrafts(List<MenuItemRequest> items) {
		Set<String> keys = new HashSet<>();
		List<MenuDraft> drafts = items.stream()
				.map(item -> new MenuDraft(MenuNames.normalize(item.name()), item.price()))
				.toList();
		for (MenuDraft draft : drafts) {
			if (!keys.add(MenuNames.key(draft.name()))) {
				throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 품목이 두 번 들어 있습니다: " + draft.name());
			}
		}
		return drafts;
	}

}

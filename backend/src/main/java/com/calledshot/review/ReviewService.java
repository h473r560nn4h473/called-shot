package com.calledshot.review;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageRepository;
import com.calledshot.image.ImageService;
import com.calledshot.menu.Menu;
import com.calledshot.menu.MenuRepository;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantRepository;
import com.calledshot.review.dto.ReviewRequest;
import com.calledshot.review.dto.ReviewResponse;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 리뷰 작성·수정·삭제. 수정·삭제는 작성자만 한다(관리자의 숨김·삭제는 관리자 기능에서).
 * 작성할 때 영수증 1장이 꼭 필요하고 사진은 5장까지 붙일 수 있다.
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

	static final int MAX_PHOTOS = 5;
	/** 영수증 글씨와 음식 사진이 잘 보이도록 일반 사진 크기(긴 변 1600px)로 저장한다. */
	static final int IMAGE_MAX_EDGE = 1600;

	private final ReviewRepository reviewRepository;
	private final RestaurantRepository restaurantRepository;
	private final MenuRepository menuRepository;
	private final UserRepository userRepository;
	private final ImageService imageService;
	private final ImageRepository imageRepository;
	private final ReviewResponses reviewResponses;
	private final Clock clock;

	/** 가게의 공개 리뷰(승인됐고 숨김·삭제 아님). viewerId 는 내 표를 표시할 때 쓰는 보는 사람(로그인 안 했으면 null). */
	@Transactional(readOnly = true)
	public PageResponse<ReviewResponse> listOf(Long restaurantId, ReviewSort sort, Long viewerId, Pageable pageable) {
		restaurantRepository.findById(restaurantId)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		Page<Review> page = switch (sort) {
			case LATEST -> reviewRepository.findByRestaurantIdAndStatusAndHiddenFalseAndDeletedAtIsNullOrderByIdDesc(
					restaurantId, ApprovalStatus.APPROVED, pageable);
			case RECOMMENDED -> reviewRepository.findPublicByRecommendation(restaurantId, ApprovalStatus.APPROVED,
					pageable);
		};
		return reviewResponses.page(page, viewerId);
	}

	@Transactional(readOnly = true)
	public PageResponse<ReviewResponse> myReviews(Long userId, Pageable pageable) {
		return reviewResponses.page(reviewRepository.findByAuthorIdAndDeletedAtIsNullOrderByIdDesc(userId, pageable),
				null);
	}

	@Transactional(readOnly = true)
	public ReviewResponse myReview(Long userId, Long reviewId) {
		Review review = reviewRepository.findById(reviewId)
				.filter(found -> found.getDeletedAt() == null && found.isWrittenBy(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		return reviewResponses.of(review);
	}

	@Transactional
	public ReviewResponse write(Long userId, Long restaurantId, ReviewRequest request, MultipartFile receipt,
			List<MultipartFile> photos) {
		Restaurant restaurant = restaurantRepository.findById(restaurantId)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		User author = userRepository.findById(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		checkVisitDate(request.visitDate());
		List<Menu> menus = eatenMenus(restaurantId, request.menuIds());
		List<MultipartFile> newPhotos = nonEmpty(photos);
		checkPhotoCount(newPhotos.size());
		if (receipt == null || receipt.isEmpty()) {
			throw new BusinessException(ErrorCode.RECEIPT_REQUIRED);
		}

		// 파일 처리는 무거우므로 입력 검사를 모두 마친 뒤에 한다.
		Image receiptImage = storeReceipt(receipt, userId);
		Review review = reviewRepository.save(Review.write(restaurant, author, receiptImage, request.rating(),
				request.content(), request.visitDate(), menus));
		receiptImage.attachTo(review.getId());
		return ReviewResponse.of(review, storePhotos(review, newPhotos, new ArrayList<>(), userId), null);
	}

	/**
	 * 승인 대기 중이면 그대로 대기하고 반려됐으면 다시 대기로 돌리며(영수증이 정리돼 없으면 새 영수증 필요) 승인됐으면 바로 반영한다.
	 * 사진은 keepPhotoIds 로 남길 것을 고르고(그 순서로) 새 사진을 뒤에 붙인다. 합쳐 5장까지.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReviewResponse edit(Long userId, Long reviewId, ReviewRequest request, MultipartFile receipt,
			List<MultipartFile> photos) {
		Review review = ownReview(userId, reviewId);
		checkVisitDate(request.visitDate());
		List<Menu> menus = eatenMenus(review.getRestaurant().getId(), request.menuIds());

		Map<Long, Image> current = photosOf(review).stream()
				.collect(Collectors.toMap(Image::getId, Function.identity()));
		Set<Long> keepIds = new LinkedHashSet<>(request.keepPhotoIds());
		if (!current.keySet().containsAll(keepIds)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "이 후기의 사진이 아닙니다.");
		}
		List<MultipartFile> newPhotos = nonEmpty(photos);
		checkPhotoCount(keepIds.size() + newPhotos.size());

		boolean newReceipt = receipt != null && !receipt.isEmpty();
		if (newReceipt && review.isApproved()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "승인된 후기의 영수증은 바꿀 수 없습니다.");
		}
		if (review.isRejected() && !newReceipt && review.getReceipt() == null) {
			throw new BusinessException(ErrorCode.RECEIPT_REQUIRED);
		}

		if (newReceipt) {
			Image old = review.getReceipt();
			Image replacement = storeReceipt(receipt, userId);
			replacement.attachTo(review.getId());
			review.replaceReceipt(replacement);
			if (old != null) {
				imageService.delete(old);
			}
		}
		if (review.isRejected()) {
			review.resubmit();
		}
		review.edit(request.rating(), request.content(), request.visitDate(), menus);

		List<Image> kept = new ArrayList<>();
		for (Long id : keepIds) {
			Image image = current.remove(id);
			image.attachTo(review.getId(), kept.size());
			kept.add(image);
		}
		current.values().forEach(imageService::delete);
		List<Image> allPhotos = storePhotos(review, newPhotos, kept, userId);
		// 수정 시각은 저장(flush)할 때 기록되므로 응답에 새 시각이 실리도록 먼저 저장한다.
		reviewRepository.flush();
		return ReviewResponse.of(review, allPhotos, null);
	}

	/** 삭제는 기록만 남기는 소프트 삭제지만 영수증과 사진은 더 쓸 일이 없어 바로 지운다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long userId, Long reviewId) {
		discard(ownReview(userId, reviewId));
	}

	/**
	 * 탈퇴하는 회원의 아직 공개되지 않은 리뷰(승인 대기·반려)를 영수증·사진과 함께 지운다.
	 * 그대로 두면 처리할 사람이 없는 영수증이 계속 남는다. 승인된 리뷰는 "탈퇴한 회원"의 글로 남긴다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void discardUnpublishedOf(Long userId) {
		for (Long id : reviewRepository.findIdsByAuthorAndStatusIn(userId,
				EnumSet.of(ApprovalStatus.PENDING, ApprovalStatus.REJECTED))) {
			reviewRepository.findByIdForUpdate(id)
					.filter(review -> !review.isDeleted() && !review.isApproved())
					.ifPresent(this::discard);
		}
	}

	/** 관리자 삭제. 부르는 쪽이 리뷰 행을 잠근 뒤 부른다. 작성자가 지울 때처럼 영수증·사진도 지운다. */
	@Transactional
	public void discardByAdmin(Long reviewId) {
		discard(reviewRepository.findById(reviewId).orElseThrow());
	}

	private void discard(Review review) {
		review.delete(LocalDateTime.now(clock));
		Image receipt = review.getReceipt();
		if (receipt != null) {
			review.detachReceipt();
			imageService.delete(receipt);
		}
		photosOf(review).forEach(imageService::delete);
	}

	/**
	 * 관리자 처리와 겹치지 않도록 리뷰 행을 잠그고 읽는다(관리자 처리도 같은 행을 잠근다).
	 * 먼저 잠근 쪽이 끝난 뒤 최신 상태를 읽어야 하므로 부르는 쪽 트랜잭션은 READ COMMITTED 다.
	 * 신고로 숨겨진 리뷰는 관리자가 처리할 때까지 고치거나 지울 수 없다(게시글·댓글과 같다).
	 */
	private Review ownReview(Long userId, Long reviewId) {
		Review review = reviewRepository.findByIdForUpdate(reviewId)
				.filter(found -> !found.isDeleted() && !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		if (!review.isWrittenBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return review;
	}

	private List<Image> photosOf(Review review) {
		return imageRepository.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.REVIEW, review.getId());
	}

	private Image storeReceipt(MultipartFile receipt, Long userId) {
		return imageService.store(receipt, ImagePurpose.RECEIPT, userId, IMAGE_MAX_EDGE);
	}

	/** 새 사진을 저장해 kept 뒤에 이어 붙이고 리뷰의 사진 전체(보여 줄 순서)를 돌려준다. */
	private List<Image> storePhotos(Review review, List<MultipartFile> files, List<Image> kept, Long userId) {
		List<Image> all = new ArrayList<>(kept);
		for (MultipartFile file : files) {
			Image image = imageService.store(file, ImagePurpose.REVIEW, userId, IMAGE_MAX_EDGE);
			image.attachTo(review.getId(), all.size());
			all.add(image);
		}
		all.sort(Comparator.comparing(Image::getSortOrder));
		return all;
	}

	private static List<MultipartFile> nonEmpty(List<MultipartFile> files) {
		return files == null ? List.of() : files.stream().filter(file -> !file.isEmpty()).toList();
	}

	private static void checkPhotoCount(int count) {
		if (count > MAX_PHOTOS) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "사진은 " + MAX_PHOTOS + "장까지 올릴 수 있습니다.");
		}
	}

	private void checkVisitDate(LocalDate visitDate) {
		if (visitDate.isAfter(LocalDate.now(clock))) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "방문일은 오늘보다 늦을 수 없습니다.");
		}
	}

	/** 먹은 메뉴는 이 가게의 공개된(숨김·삭제 아닌) 메뉴여야 한다. */
	private List<Menu> eatenMenus(Long restaurantId, List<Long> menuIds) {
		List<Long> distinctIds = menuIds.stream().distinct().toList();
		List<Menu> menus = menuRepository.findAllById(distinctIds).stream()
				.filter(menu -> menu.getRestaurant().getId().equals(restaurantId))
				.filter(menu -> !menu.isHidden() && !menu.isDeleted())
				.sorted(Comparator.comparing(Menu::getId))
				.toList();
		if (menus.size() != distinctIds.size()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "이 가게의 메뉴가 아닙니다.");
		}
		return menus;
	}

}

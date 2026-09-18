package com.calledshot.review;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.menu.Menu;
import com.calledshot.menu.MenuRepository;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantRepository;
import com.calledshot.review.dto.ReviewRequest;
import com.calledshot.review.dto.ReviewResponse;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/** 리뷰 작성·수정·삭제. 수정·삭제는 작성자만 한다(관리자의 숨김·삭제는 관리자 기능에서). */
@Service
@RequiredArgsConstructor
public class ReviewService {

	private final ReviewRepository reviewRepository;
	private final RestaurantRepository restaurantRepository;
	private final MenuRepository menuRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	/** 가게의 공개 리뷰(승인됐고 숨김·삭제 아님)를 최신순으로. */
	@Transactional(readOnly = true)
	public PageResponse<ReviewResponse> listOf(Long restaurantId, Pageable pageable) {
		restaurantRepository.findById(restaurantId)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		return PageResponse.of(reviewRepository.findByRestaurantIdAndStatusAndHiddenFalseAndDeletedAtIsNullOrderByIdDesc(
				restaurantId, ApprovalStatus.APPROVED, pageable), ReviewResponse::from);
	}

	@Transactional(readOnly = true)
	public PageResponse<ReviewResponse> myReviews(Long userId, Pageable pageable) {
		return PageResponse.of(reviewRepository.findByAuthorIdAndDeletedAtIsNullOrderByIdDesc(userId, pageable),
				ReviewResponse::from);
	}

	@Transactional(readOnly = true)
	public ReviewResponse myReview(Long userId, Long reviewId) {
		Review review = reviewRepository.findById(reviewId)
				.filter(found -> found.getDeletedAt() == null && found.isWrittenBy(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		return ReviewResponse.from(review);
	}

	@Transactional
	public ReviewResponse write(Long userId, Long restaurantId, ReviewRequest request) {
		Restaurant restaurant = restaurantRepository.findById(restaurantId)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		User author = userRepository.findById(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		checkVisitDate(request.visitDate());
		Review review = reviewRepository.save(Review.write(restaurant, author, request.rating(), request.content(),
				request.visitDate(), eatenMenus(restaurantId, request.menuIds())));
		return ReviewResponse.from(review);
	}

	@Transactional
	public ReviewResponse edit(Long userId, Long reviewId, ReviewRequest request) {
		Review review = ownReview(userId, reviewId);
		checkVisitDate(request.visitDate());
		review.edit(request.rating(), request.content(), request.visitDate(),
				eatenMenus(review.getRestaurant().getId(), request.menuIds()));
		return ReviewResponse.from(review);
	}

	@Transactional
	public void delete(Long userId, Long reviewId) {
		ownReview(userId, reviewId).delete(LocalDateTime.now(clock));
	}

	private Review ownReview(Long userId, Long reviewId) {
		Review review = reviewRepository.findById(reviewId)
				.filter(found -> !found.isDeleted())
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
		if (!review.isWrittenBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return review;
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
				.sorted((a, b) -> Long.compare(a.getId(), b.getId()))
				.toList();
		if (menus.size() != distinctIds.size()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "이 가게의 메뉴가 아닙니다.");
		}
		return menus;
	}

}

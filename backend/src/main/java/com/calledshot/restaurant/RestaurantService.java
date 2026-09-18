package com.calledshot.restaurant;

import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.menu.MenuRepository;
import com.calledshot.menu.submission.MenuSubmissionRepository;
import com.calledshot.restaurant.dto.RestaurantDetail;
import com.calledshot.restaurant.dto.RestaurantSearchRequest;
import com.calledshot.restaurant.dto.RestaurantSummary;
import com.calledshot.review.ReviewRepository;

@Service
@RequiredArgsConstructor
public class RestaurantService {

	private final RestaurantRepository restaurantRepository;
	private final MenuRepository menuRepository;
	private final MenuSubmissionRepository submissionRepository;
	private final ReviewRepository reviewRepository;
	private final RestaurantFinder restaurantFinder;

	@Transactional(readOnly = true)
	public RestaurantDetail getDetail(Long id) {
		Restaurant restaurant = restaurantRepository.findById(id)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		String menuBoardPhotoUrl = submissionRepository.findWithPhoto(id, ApprovalStatus.APPROVED).stream()
				.findFirst()
				.map(submission -> submission.getImage().url())
				.orElse(null);
		return RestaurantDetail.of(restaurant,
				menuRepository.findByRestaurantIdAndHiddenFalseAndDeletedAtIsNullOrderByIdAsc(id), menuBoardPhotoUrl,
				reviewRepository.ratingOf(id, ApprovalStatus.APPROVED));
	}

	@Transactional(readOnly = true)
	public List<RestaurantSummary> search(RestaurantSearchRequest request) {
		GeoPoint near = new GeoPoint(request.lat(), request.lng());
		return restaurantFinder.search(request.query(), near).stream()
				.map(restaurant -> RestaurantSummary.of(restaurant, near))
				.toList();
	}

}

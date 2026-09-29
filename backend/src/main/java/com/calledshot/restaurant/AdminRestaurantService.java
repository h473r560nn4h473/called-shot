package com.calledshot.restaurant;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.util.LikePatterns;
import com.calledshot.global.web.PageResponse;
import com.calledshot.restaurant.dto.AdminRestaurantResponse;

/** 관리자의 음식점 관리: 찾기와 숨김(폐업 등이고 사유 필수)·해제. 숨긴 가게는 뽑기·검색·상세에서 빠진다. */
@Service
@RequiredArgsConstructor
public class AdminRestaurantService {

	private final RestaurantRepository restaurantRepository;
	private final AdminActionLogger actionLogger;

	/** keyword 는 가게 이름 부분 일치이고 hidden 은 숨김 여부(null 이면 모두). */
	@Transactional(readOnly = true)
	public PageResponse<AdminRestaurantResponse> search(String keyword, Boolean hidden, Pageable pageable) {
		Specification<Restaurant> spec = (root, query, cb) -> cb.conjunction();
		if (keyword != null && !keyword.isBlank()) {
			String pattern = LikePatterns.containing(keyword.strip());
			spec = spec.and((root, query, cb) -> cb.like(root.get("name"), pattern, LikePatterns.ESCAPE));
		}
		if (hidden != null) {
			spec = spec.and((root, query, cb) -> cb.equal(root.get("hidden"), hidden));
		}
		return PageResponse.of(restaurantRepository.findAll(spec, pageable), AdminRestaurantResponse::from);
	}

	/** 이미 숨긴 가게면 사유만 새로 적는다. */
	@Transactional
	public void hide(Long adminId, Long restaurantId, String reason) {
		existing(restaurantId);
		restaurantRepository.setHidden(restaurantId, true, reason.strip());
		actionLogger.log(adminId, AdminAction.HIDE, AdminTargetType.RESTAURANT, restaurantId, reason.strip());
	}

	@Transactional
	public void unhide(Long adminId, Long restaurantId) {
		if (existing(restaurantId).isHidden()) {
			restaurantRepository.setHidden(restaurantId, false, null);
			actionLogger.log(adminId, AdminAction.UNHIDE, AdminTargetType.RESTAURANT, restaurantId, null);
		}
	}

	private Restaurant existing(Long restaurantId) {
		return restaurantRepository.findById(restaurantId)
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
	}

}

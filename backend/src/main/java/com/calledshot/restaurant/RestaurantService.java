package com.calledshot.restaurant;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.menu.MenuRepository;
import com.calledshot.restaurant.dto.RestaurantDetail;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RestaurantService {

	private final RestaurantRepository restaurantRepository;
	private final MenuRepository menuRepository;

	public RestaurantDetail getDetail(Long id) {
		Restaurant restaurant = restaurantRepository.findById(id)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
		return RestaurantDetail.of(restaurant,
				menuRepository.findByRestaurantIdAndHiddenFalseAndDeletedAtIsNullOrderByIdAsc(id));
	}

}

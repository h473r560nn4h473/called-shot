package com.calledshot.restaurant.dto;

import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantSource;

/** 관리자 음식점 목록의 한 줄. hiddenReason 은 숨겼을 때만 있다. */
public record AdminRestaurantResponse(Long id, String name, RestaurantSource source, String category,
		String roadAddress, boolean hidden, String hiddenReason) {

	public static AdminRestaurantResponse from(Restaurant restaurant) {
		return new AdminRestaurantResponse(restaurant.getId(), restaurant.getName(), restaurant.getSource(),
				restaurant.getCategoryName(), restaurant.getRoadAddress(), restaurant.isHidden(),
				restaurant.getHiddenReason());
	}

}

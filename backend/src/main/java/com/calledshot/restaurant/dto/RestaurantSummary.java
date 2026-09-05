package com.calledshot.restaurant.dto;

import com.calledshot.global.geo.GeoPoint;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;

/** 검색 결과 목록의 한 줄. 주소는 도로명을 우선 보여준다. */
public record RestaurantSummary(Long id, String name, FoodGroup foodGroup, String category, String address, long distanceM) {

	public static RestaurantSummary of(Restaurant restaurant, GeoPoint from) {
		String address = restaurant.getRoadAddress() != null ? restaurant.getRoadAddress() : restaurant.getAddress();
		return new RestaurantSummary(restaurant.getId(), restaurant.getName(), restaurant.getFoodGroup(),
				restaurant.getCategoryName(), address,
				Math.round(from.distanceTo(restaurant.point())));
	}

}

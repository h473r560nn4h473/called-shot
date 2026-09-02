package com.calledshot.restaurant.dto;

import java.util.List;

import com.calledshot.menu.Menu;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;

public record RestaurantDetail(
		Long id,
		String name,
		FoodGroup foodGroup,
		String category,
		String address,
		String roadAddress,
		double lat,
		double lng,
		List<MenuItem> menus) {

	public record MenuItem(Long id, String name, Integer price) {

		static MenuItem from(Menu menu) {
			return new MenuItem(menu.getId(), menu.getName(), menu.getPrice());
		}

	}

	public static RestaurantDetail of(Restaurant restaurant, List<Menu> menus) {
		return new RestaurantDetail(
				restaurant.getId(),
				restaurant.getName(),
				restaurant.getFoodGroup(),
				restaurant.getCategoryName(),
				restaurant.getAddress(),
				restaurant.getRoadAddress(),
				restaurant.getLat().doubleValue(),
				restaurant.getLng().doubleValue(),
				menus.stream().map(MenuItem::from).toList());
	}

}

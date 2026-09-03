package com.calledshot.pick.dto;

import com.calledshot.menu.Menu;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;

public record PickResponse(RestaurantItem restaurant, MenuItem menu, long distanceM) {

	public record RestaurantItem(Long id, String name, FoodGroup foodGroup, String category, double lat, double lng) {

		public static RestaurantItem from(Restaurant restaurant) {
			return new RestaurantItem(restaurant.getId(), restaurant.getName(), restaurant.getFoodGroup(),
					restaurant.getCategoryName(), restaurant.getLat().doubleValue(), restaurant.getLng().doubleValue());
		}

	}

	public record MenuItem(Long id, String name, Integer price, boolean isDefault) {

		/** 등록된 메뉴가 없는 가게에서 대신 내주는 기본 메뉴. */
		public static MenuItem water() {
			return new MenuItem(null, "물", null, true);
		}

		/** 편의점은 상품이 너무 많아 메뉴 대신 흔한 상품 종류 하나를 내준다. */
		public static MenuItem convenience(String name) {
			return new MenuItem(null, name, null, true);
		}

		public static MenuItem from(Menu menu) {
			return new MenuItem(menu.getId(), menu.getName(), menu.getPrice(), false);
		}

	}

}

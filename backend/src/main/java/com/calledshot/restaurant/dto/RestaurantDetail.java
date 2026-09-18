package com.calledshot.restaurant.dto;

import java.util.List;

import com.calledshot.menu.Menu;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.review.RatingSummary;

public record RestaurantDetail(
		Long id,
		String name,
		FoodGroup foodGroup,
		String category,
		String address,
		String roadAddress,
		double lat,
		double lng,
		List<MenuItem> menus,
		String menuBoardPhotoUrl,
		RatingSummary rating) {

	public record MenuItem(Long id, String name, Integer price) {

		static MenuItem from(Menu menu) {
			return new MenuItem(menu.getId(), menu.getName(), menu.getPrice());
		}

	}

	/** menuBoardPhotoUrl 은 가장 최근에 승인된 메뉴판 사진(없으면 null). rating 은 공개 리뷰의 평균 별점·개수. */
	public static RestaurantDetail of(Restaurant restaurant, List<Menu> menus, String menuBoardPhotoUrl,
			RatingSummary rating) {
		return new RestaurantDetail(
				restaurant.getId(),
				restaurant.getName(),
				restaurant.getFoodGroup(),
				restaurant.getCategoryName(),
				restaurant.getAddress(),
				restaurant.getRoadAddress(),
				restaurant.getLat().doubleValue(),
				restaurant.getLng().doubleValue(),
				menus.stream().map(MenuItem::from).toList(),
				menuBoardPhotoUrl,
				rating);
	}

}

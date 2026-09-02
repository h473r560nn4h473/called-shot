package com.calledshot.restaurant;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.calledshot.menu.Menu;
import com.calledshot.menu.MenuRepository;
import com.calledshot.support.IntegrationTest;

class RestaurantRepositoryTest extends IntegrationTest {

	@Autowired
	RestaurantRepository restaurantRepository;

	@Autowired
	MenuRepository menuRepository;

	@Test
	void menuFinderSkipsHiddenAndDeletedMenus() {
		long restaurantId = insertRestaurant("1001", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779);
		insertMenu(restaurantId, "순대국밥", 9000);
		insertMenu(restaurantId, "숨긴 메뉴", 8000, true, false);
		insertMenu(restaurantId, "지운 메뉴", 7000, false, true);

		List<Menu> menus = menuRepository.findByRestaurantIdAndHiddenFalseAndDeletedAtIsNullOrderByIdAsc(restaurantId);

		assertThat(menus).extracting(Menu::getName).containsExactly("순대국밥");
	}

	@Test
	void foodGroupIsStored() {
		long barId = insertRestaurant("1002", "호프집", FoodGroup.BAR, 37.5663, 126.9779);
		long gukbapId = insertRestaurant("1003", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779);

		assertThat(restaurantRepository.findById(barId).orElseThrow().getFoodGroup()).isEqualTo(FoodGroup.BAR);
		assertThat(restaurantRepository.findById(gukbapId).orElseThrow().getFoodGroup()).isEqualTo(FoodGroup.KOREAN);
	}

	@Test
	void restaurantMapsAllColumns() {
		long id = insertRestaurant("1004", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779);

		Restaurant restaurant = restaurantRepository.findById(id).orElseThrow();

		assertThat(restaurant.getName()).isEqualTo("국밥집");
		assertThat(restaurant.getSource()).isEqualTo(RestaurantSource.PUBLIC_DATA);
		assertThat(restaurant.getSourceId()).isEqualTo("1004");
		assertThat(restaurant.getFoodGroup()).isEqualTo(FoodGroup.KOREAN);
		assertThat(restaurant.getCategoryName()).isEqualTo("음식 › 한식 › 국/탕/찌개류");
		assertThat(restaurant.getLat()).isEqualByComparingTo(new BigDecimal("37.5663"));
		assertThat(restaurant.getLng()).isEqualByComparingTo(new BigDecimal("126.9779"));
		assertThat(restaurant.isUpdatedByMember()).isFalse();
		assertThat(restaurant.getCreatedAt()).isNotNull();
		assertThat(restaurant.isHidden()).isFalse();
	}

}

package com.calledshot.pick;

import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.menu.Menu;
import com.calledshot.menu.MenuRepository;
import com.calledshot.pick.dto.PickRequest;
import com.calledshot.pick.dto.PickResponse;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantFinder;
import com.calledshot.restaurant.RestaurantPoint;
import com.calledshot.restaurant.RestaurantRepository;

/** 뽑기. 저장된 가게에서 반경·종류로 후보를 고르고 그중 하나와 메뉴 하나를 함께 고른다. */
@Service
@RequiredArgsConstructor
public class PickService {

	private final RestaurantFinder restaurantFinder;
	private final RestaurantRepository restaurantRepository;
	private final MenuRepository menuRepository;
	private final PickLogRepository pickLogRepository;
	private final RandomGenerator randomGenerator;

	/** 메뉴가 없는 가게면 "물"을 메뉴로 주고 편의점이면 흔한 상품 종류 하나를 준다. */
	@Transactional
	public PickResponse pick(PickRequest request, Long userId) {
		GeoPoint user = new GeoPoint(request.lat(), request.lng());
		int radius = request.radius();
		List<RestaurantPoint> candidates = filterCandidates(
				restaurantFinder.findNearby(user, radius, request.groupsOrDefault()), user, radius);
		if (candidates.isEmpty()) {
			throw new BusinessException(ErrorCode.NO_RESTAURANT_IN_RADIUS);
		}
		Restaurant chosen = restaurantRepository.findById(
				candidates.get(randomGenerator.nextInt(candidates.size())).id()).orElseThrow();
		PickResponse.MenuItem menu;
		Long menuId = null;
		if (chosen.getFoodGroup() == FoodGroup.CONVENIENCE) {
			menu = PickResponse.MenuItem.convenience(ConvenienceMenus.pick(randomGenerator));
		}
		else {
			List<Menu> menus = menuRepository.findByRestaurantIdAndHiddenFalseAndDeletedAtIsNullOrderByIdAsc(
					chosen.getId());
			Menu chosenMenu = menus.isEmpty() ? null : menus.get(randomGenerator.nextInt(menus.size()));
			menu = chosenMenu == null ? PickResponse.MenuItem.water() : PickResponse.MenuItem.from(chosenMenu);
			menuId = chosenMenu == null ? null : chosenMenu.getId();
		}
		pickLogRepository.save(PickLog.of(chosen.getId(), menuId, userId, radius));
		return new PickResponse(PickResponse.RestaurantItem.from(chosen), menu,
				Math.round(user.distanceTo(chosen.point())));
	}

	// 네모로 찾은 후보를 실제 거리로 한 번 더 거른다. 같은 조건이면 같은 순서가 되도록 id로 정렬한다.
	private List<RestaurantPoint> filterCandidates(List<RestaurantPoint> nearby, GeoPoint user, int radius) {
		return nearby.stream()
				.filter(candidate -> user.distanceTo(candidate.point()) <= radius)
				.sorted(Comparator.comparing(RestaurantPoint::id))
				.toList();
	}

}

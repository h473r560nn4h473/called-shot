package com.calledshot.restaurant;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.global.geo.GeoPoint;
import com.calledshot.global.geo.Rect;

/** 저장된 가게에서 주변 가게와 이름이 맞는 가게를 찾는다. 숨긴 가게는 늘 뺀다. */
@Component
@RequiredArgsConstructor
public class RestaurantFinder {

	// 검색은 내 위치에서 사방 20km 네모 안만 본다.
	private static final int SEARCH_RADIUS_M = 20_000;
	private static final int SEARCH_LIMIT = 30;

	private final RestaurantRepository restaurantRepository;

	/** 반경을 감싸는 네모 안의 가게 좌표. 네모 모서리 쪽은 반경 밖일 수 있어 부르는 쪽이 실제 거리로 한 번 더 거른다. */
	public List<RestaurantPoint> findNearby(GeoPoint center, int radiusM, Set<FoodGroup> groups) {
		Rect rect = Rect.around(center, radiusM);
		return restaurantRepository.findPoints(groups, BigDecimal.valueOf(rect.minLat()),
				BigDecimal.valueOf(rect.maxLat()), BigDecimal.valueOf(rect.minLng()), BigDecimal.valueOf(rect.maxLng()));
	}

	/** 이름에 검색어가 들어간 가게를 가까운 순으로 최대 30곳. 자르기는 DB 에서 하고 순서만 실제 거리로 다시 맞춘다. */
	public List<Restaurant> search(String query, GeoPoint near) {
		Rect rect = Rect.around(near, SEARCH_RADIUS_M);
		return restaurantRepository.searchNearest(likePattern(query),
				BigDecimal.valueOf(rect.minLat()), BigDecimal.valueOf(rect.maxLat()),
				BigDecimal.valueOf(rect.minLng()), BigDecimal.valueOf(rect.maxLng()),
				near.lat(), near.lng(), Math.cos(Math.toRadians(near.lat())), SEARCH_LIMIT).stream()
				.sorted(Comparator.comparingDouble(restaurant -> near.distanceTo(restaurant.point())))
				.toList();
	}

	// 검색어의 % 와 _ 는 LIKE 의 특수 문자라 글자 그대로 찾도록 걸러 낸다.
	private static String likePattern(String query) {
		String escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		return "%" + escaped + "%";
	}

}

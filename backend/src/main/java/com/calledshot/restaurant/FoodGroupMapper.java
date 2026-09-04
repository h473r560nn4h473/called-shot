package com.calledshot.restaurant;

import java.util.Map;
import java.util.Optional;

/**
 * 상가정보의 상권업종 코드(대·중·소분류)를 가게 종류로 바꾼다. 소분류를 먼저 보고 없으면 중분류를 본다.
 * 어느 쪽에도 없는 음식 업종은 기타(ETC)로 둔다. 한 종류에 몰리지 않도록 분식 같은 다른 종류에 섞지 않는다.
 */
public final class FoodGroupMapper {

	private static final String FOOD = "I2";

	private static final Map<String, FoodGroup> BY_SMALL = Map.ofEntries(
			Map.entry("I21003", FoodGroup.FAST_FOOD), // 피자
			Map.entry("I21004", FoodGroup.FAST_FOOD), // 버거
			Map.entry("I21005", FoodGroup.FAST_FOOD), // 토스트/샌드위치/샐러드
			Map.entry("I21006", FoodGroup.FAST_FOOD), // 치킨
			Map.entry("I21007", FoodGroup.SNACK), // 김밥/만두/분식
			Map.entry("I21099", FoodGroup.SNACK), // 그 외 기타 간이 음식점
			Map.entry("I21201", FoodGroup.CAFE), // 카페
			Map.entry("I21001", FoodGroup.CAFE), // 빵/도넛
			Map.entry("I21002", FoodGroup.CAFE), // 떡/한과
			Map.entry("I21008", FoodGroup.CAFE), // 아이스크림/빙수
			Map.entry("G20405", FoodGroup.CONVENIENCE)); // 편의점

	private static final Map<String, FoodGroup> BY_MIDDLE = Map.of(
			"I201", FoodGroup.KOREAN,
			"I202", FoodGroup.CHINESE,
			"I203", FoodGroup.JAPANESE,
			"I204", FoodGroup.WESTERN, // 서양식
			"I205", FoodGroup.WORLD, // 동남아시아
			"I206", FoodGroup.WORLD, // 기타 외국
			"I207", FoodGroup.CAFETERIA, // 구내식당·뷔페
			"I211", FoodGroup.BAR); // 주점

	/** fallback 은 표에 없는 음식 업종이라 기타로 둔 경우. */
	public record Mapping(FoodGroup group, boolean fallback) {
	}

	private FoodGroupMapper() {
	}

	/** 음식 업종도 편의점도 아니면 빈 값(가져오지 않는다). */
	public static Optional<Mapping> of(String largeCode, String middleCode, String smallCode) {
		FoodGroup group = BY_SMALL.get(smallCode);
		if (group == null && FOOD.equals(largeCode)) {
			group = BY_MIDDLE.get(middleCode);
		}
		if (group != null) {
			return Optional.of(new Mapping(group, false));
		}
		return FOOD.equals(largeCode) ? Optional.of(new Mapping(FoodGroup.ETC, true)) : Optional.empty();
	}

}

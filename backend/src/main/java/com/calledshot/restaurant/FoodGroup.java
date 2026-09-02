package com.calledshot.restaurant;

import java.util.EnumSet;
import java.util.Set;

/** 뽑기 필터에 쓰는 가게 종류. 끔이 기본인 종류는 사용자가 켜야 뽑기 후보에 들어간다. */
public enum FoodGroup {

	KOREAN("한식", true),
	CHINESE("중식", true),
	JAPANESE("일식", true),
	WESTERN("양식", true),
	WORLD("아시아·세계", true),
	FAST_FOOD("패스트푸드", true),
	SNACK("분식", true),
	/** 상권업종 코드가 어느 종류에도 맞지 않는 음식점(새로 생긴 업종 등). */
	ETC("기타", true),
	CAFETERIA("구내식당·뷔페", false),
	BAR("술집", false),
	CAFE("카페·빵집", false),
	CONVENIENCE("편의점", false);

	private final String label;
	private final boolean onByDefault;

	FoodGroup(String label, boolean onByDefault) {
		this.label = label;
		this.onByDefault = onByDefault;
	}

	/** 화면에 보이는 이름. 회원 제보로 생긴 가게는 업종 이름 대신 이 이름을 쓴다. */
	public String label() {
		return label;
	}

	/** 뽑기에서 종류를 고르지 않았을 때 쓰는 종류들. */
	public static Set<FoodGroup> defaults() {
		Set<FoodGroup> groups = EnumSet.noneOf(FoodGroup.class);
		for (FoodGroup group : values()) {
			if (group.onByDefault) {
				groups.add(group);
			}
		}
		return groups;
	}

}

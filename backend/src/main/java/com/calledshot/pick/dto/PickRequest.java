package com.calledshot.pick.dto;

import java.util.Set;

import com.calledshot.restaurant.FoodGroup;

/** groups 는 `groups=KOREAN` 에 다른 종류를 쉼표로 잇거나 같은 이름을 여러 번 보낸다. */
public record PickRequest(Double lat, Double lng, Integer radius, Set<FoodGroup> groups) {

	/** 종류를 안 골랐으면 기본 종류(술집·카페·편의점·구내식당 뺀 나머지)로 뽑는다. */
	public Set<FoodGroup> groupsOrDefault() {
		return groups == null || groups.isEmpty() ? FoodGroup.defaults() : groups;
	}

}

package com.calledshot.pick.dto;

import java.util.Set;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.calledshot.global.validation.AllowedValues;
import com.calledshot.restaurant.FoodGroup;

public record PickRequest(
		@NotNull(message = "필수 값입니다.")
		@DecimalMin(value = "-90", message = "위도가 올바르지 않습니다.")
		@DecimalMax(value = "90", message = "위도가 올바르지 않습니다.")
		Double lat,

		@NotNull(message = "필수 값입니다.")
		@DecimalMin(value = "-180", message = "경도가 올바르지 않습니다.")
		@DecimalMax(value = "180", message = "경도가 올바르지 않습니다.")
		Double lng,

		@NotNull(message = "필수 값입니다.")
		@AllowedValues(value = {300, 500, 1000, 2000}, message = "반경은 300, 500, 1000, 2000 중 하나여야 합니다.")
		Integer radius,

		/** 뽑을 가게 종류. `groups=KOREAN` 에 다른 종류를 쉼표로 잇거나 같은 이름을 여러 번 보낸다. */
		Set<FoodGroup> groups) {

	/** 종류를 안 골랐으면 기본 종류(술집·카페·편의점·구내식당 뺀 나머지)로 뽑는다. */
	public Set<FoodGroup> groupsOrDefault() {
		return groups == null || groups.isEmpty() ? FoodGroup.defaults() : groups;
	}

}

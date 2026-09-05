package com.calledshot.restaurant.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RestaurantSearchRequest(
		@NotBlank(message = "검색어를 입력해 주세요.")
		@Size(max = 50, message = "검색어는 50자 이하로 입력해 주세요.")
		String query,

		@NotNull(message = "필수 값입니다.")
		@DecimalMin(value = "-90", message = "위도가 올바르지 않습니다.")
		@DecimalMax(value = "90", message = "위도가 올바르지 않습니다.")
		Double lat,

		@NotNull(message = "필수 값입니다.")
		@DecimalMin(value = "-180", message = "경도가 올바르지 않습니다.")
		@DecimalMax(value = "180", message = "경도가 올바르지 않습니다.")
		Double lng) {
}

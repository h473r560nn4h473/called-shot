package com.calledshot.restaurant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HideRestaurantRequest(
		@NotBlank(message = "숨기는 이유를 입력해 주세요(예: 폐업).")
		@Size(max = 200, message = "이유는 200자 이하로 입력해 주세요.")
		String reason) {
}

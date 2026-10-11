package com.calledshot.menu.submission.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 메뉴 하나. 가격은 모르면 비워 둔다. */
public record MenuItemRequest(
		@NotBlank(message = "품목 이름을 입력해 주세요.")
		@Size(max = 50, message = "품목 이름은 50자 이하로 입력해 주세요.")
		String name,

		@Min(value = 0, message = "가격은 0원 이상이어야 합니다.")
		@Max(value = 10_000_000, message = "가격이 너무 큽니다.")
		Integer price) {
}

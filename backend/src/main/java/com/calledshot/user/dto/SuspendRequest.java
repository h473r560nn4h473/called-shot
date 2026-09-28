package com.calledshot.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** days 가 null 이면 무기한 정지. */
public record SuspendRequest(
		@Min(value = 1, message = "정지 기간은 1~365일입니다.") @Max(value = 365, message = "정지 기간은 1~365일입니다.")
		Integer days,

		@NotBlank(message = "정지 사유를 입력해 주세요.")
		@Size(max = 200, message = "정지 사유는 200자 이하로 입력해 주세요.")
		String reason) {
}

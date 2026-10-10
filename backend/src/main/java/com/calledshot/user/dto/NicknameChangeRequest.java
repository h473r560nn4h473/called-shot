package com.calledshot.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record NicknameChangeRequest(
		@NotBlank(message = "별명을 입력해 주세요.")
		@Pattern(regexp = "^[가-힣a-zA-Z0-9]{2,12}$", message = "별명은 2~12자의 한글, 영문, 숫자만 쓸 수 있습니다.")
		String nickname) {
}

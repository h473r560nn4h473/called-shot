package com.calledshot.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PasswordChangeRequest(
		@NotBlank(message = "현재 비밀번호를 입력해 주세요.")
		String currentPassword,

		@NotBlank(message = "새 비밀번호를 입력해 주세요.")
		@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$",
				message = "비밀번호는 8~64자이며 영문과 숫자를 모두 포함해야 합니다.")
		String newPassword) {
}

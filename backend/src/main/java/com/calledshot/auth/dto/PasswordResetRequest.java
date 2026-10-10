package com.calledshot.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PasswordResetRequest(
		@NotBlank(message = "전자우편 인증이 필요합니다.")
		String verificationToken,

		@NotBlank(message = "새 비밀번호를 입력해 주세요.")
		// 가입과 같은 규칙. BCrypt의 72바이트 한계를 넘지 않도록 ASCII만 받는다.
		@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$",
				message = "비밀번호는 공백을 제외한 영문·숫자·특수문자 8~64자이며 영문과 숫자를 모두 포함해야 합니다.")
		String newPassword) {
}

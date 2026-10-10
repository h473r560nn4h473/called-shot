package com.calledshot.auth.verification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.calledshot.auth.verification.VerificationPurpose;

public record VerificationConfirmRequest(
		@NotBlank(message = "전자우편을 입력해 주세요.")
		String email,

		@NotNull(message = "인증 용도를 선택해 주세요.")
		VerificationPurpose purpose,

		@NotBlank(message = "인증코드를 입력해 주세요.")
		@Pattern(regexp = "^\\d{6}$", message = "인증코드는 6자리 숫자입니다.")
		String code) {
}

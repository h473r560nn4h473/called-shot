package com.calledshot.auth.verification.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.calledshot.auth.verification.VerificationPurpose;

public record VerificationRequest(
		@NotBlank(message = "전자우편을 입력해 주세요.")
		@Email(message = "전자우편 형식이 올바르지 않습니다.")
		@Size(max = 100, message = "전자우편은 100자 이하로 입력해 주세요.")
		String email,

		@NotNull(message = "인증 용도를 선택해 주세요.")
		VerificationPurpose purpose) {

	public VerificationRequest {
		email = email == null ? null : email.strip();
	}

}

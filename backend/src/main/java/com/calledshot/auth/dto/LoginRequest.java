package com.calledshot.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
		@NotBlank(message = "전자우편을 입력해 주세요.") String email,
		@NotBlank(message = "비밀번호를 입력해 주세요.") String password) {
}

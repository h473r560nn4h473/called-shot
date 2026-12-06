package com.calledshot.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 길이는 가입할 때 받는 한도와 같다. 그보다 긴 값은 맞을 수 없으므로 DB 에 묻기 전에 거절한다. */
public record LoginRequest(
		@NotBlank(message = "전자우편을 입력해 주세요.")
		@Size(max = 100, message = "전자우편은 100자 이하로 입력해 주세요.")
		String email,
		@NotBlank(message = "비밀번호를 입력해 주세요.")
		@Size(max = 64, message = "비밀번호는 64자 이하로 입력해 주세요.")
		String password) {
}

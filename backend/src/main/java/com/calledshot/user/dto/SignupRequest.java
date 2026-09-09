package com.calledshot.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
		@NotBlank(message = "이메일을 입력해 주세요.")
		@Email(message = "이메일 형식이 올바르지 않습니다.")
		@Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요.")
		String email,

		@NotBlank(message = "비밀번호를 입력해 주세요.")
		// 영문·숫자·특수문자(ASCII)만 받는다. BCrypt는 72바이트를 넘는 비밀번호를 처리하지 못하는데 64자 ASCII는 64바이트다.
		@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$",
				message = "비밀번호는 공백을 제외한 영문·숫자·특수문자 8~64자이며 영문과 숫자를 모두 포함해야 합니다.")
		String password,

		@NotBlank(message = "닉네임을 입력해 주세요.")
		@Pattern(regexp = "^[가-힣a-zA-Z0-9]{2,12}$", message = "닉네임은 2~12자의 한글, 영문, 숫자만 쓸 수 있습니다.")
		String nickname) {

	// 앞뒤 공백 때문에 이메일 형식 검사에서 떨어지지 않도록 검증 전에 먼저 다듬는다.
	public SignupRequest {
		email = email == null ? null : email.strip();
	}

}

package com.calledshot.user.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 이메일은 직접 받지 않고 이메일 인증을 마치고 받은 토큰으로 대신한다. */
public record SignupRequest(
		@NotBlank(message = "전자우편 인증이 필요합니다.")
		String verificationToken,

		@NotBlank(message = "비밀번호를 입력해 주세요.")
		// 영문·숫자·특수문자(ASCII)만 받는다. BCrypt는 72바이트를 넘는 비밀번호를 처리하지 못하는데 64자 ASCII는 64바이트다.
		@Pattern(regexp = SignupRequest.PASSWORD_REGEX,
				message = "비밀번호는 공백을 제외한 영문·숫자·특수문자 8~64자이며 영문과 숫자를 모두 포함해야 합니다.")
		String password,

		@NotBlank(message = "별명을 입력해 주세요.")
		@Pattern(regexp = "^[가-힣a-zA-Z0-9]{2,12}$", message = "별명은 2~12자의 한글, 영문, 숫자만 쓸 수 있습니다.")
		String nickname,

		// 만 14세 이상 확인과 이용약관·위치기반서비스 이용약관 동의를 화면에서 모두 받아야 true 로 온다
		@NotNull(message = "약관에 동의해야 가입할 수 있습니다.")
		@AssertTrue(message = "약관에 동의해야 가입할 수 있습니다.")
		Boolean agreedToTerms) {

	/** 관리자 명령도 같은 규칙을 쓴다. */
	public static final String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$";

}

package com.calledshot.auth.verification;

/** 인증코드를 어디에 쓰려는지. 가입용 인증으로 비밀번호를 바꾸는 식의 돌려쓰기를 막는다. */
public enum VerificationPurpose {
	SIGNUP,
	PASSWORD_RESET
}

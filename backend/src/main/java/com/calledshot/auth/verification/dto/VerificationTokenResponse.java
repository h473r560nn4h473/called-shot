package com.calledshot.auth.verification.dto;

/** 가입·비밀번호 재설정 요청에 함께 보내는 한 번 쓰는 인증 토큰. */
public record VerificationTokenResponse(String verificationToken) {
}

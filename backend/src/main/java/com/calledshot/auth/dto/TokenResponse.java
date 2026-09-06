package com.calledshot.auth.dto;

/** expiresIn 은 Access 토큰이 유효한 시간(초). */
public record TokenResponse(String accessToken, long expiresIn) {
}

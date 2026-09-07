package com.calledshot.auth;

import com.calledshot.auth.dto.TokenResponse;

/** 응답 본문으로 나갈 Access 토큰과 쿠키로 나갈 Refresh 토큰 원문. */
public record IssuedTokens(TokenResponse body, String refreshToken) {
}

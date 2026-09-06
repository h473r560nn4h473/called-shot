package com.calledshot.global.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 jwt.* 설정. secret은 Base64로 인코딩한 32바이트 이상의 값이어야 한다. */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {
}

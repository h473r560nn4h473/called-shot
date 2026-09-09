package com.calledshot.global.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

import com.calledshot.user.Role;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/**
 * Access 토큰(JWT)을 만들고 검증한다. 토큰에는 회원 id(subject)와 권한(role)만 담는다.
 * 만료 확인에도 주입받은 Clock을 써서 테스트에서 시간을 흘려 만료를 확인할 수 있다.
 */
@Component
public class JwtProvider {

	private static final String ROLE_CLAIM = "role";

	private final SecretKey key;
	private final JwtProperties properties;
	private final Clock clock;

	public JwtProvider(JwtProperties properties, Clock clock) {
		this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
		this.properties = properties;
		this.clock = clock;
	}

	public String createAccessToken(Long userId, Role role) {
		Instant now = clock.instant();
		return Jwts.builder()
				.subject(String.valueOf(userId))
				.claim(ROLE_CLAIM, role.name())
				.issuedAt(Date.from(now))
				.expiration(Date.from(now.plus(properties.accessTokenTtl())))
				.signWith(key)
				.compact();
	}

	/** 서명이 맞고 만료되지 않은 토큰이면 회원 정보를 돌려주고 아니면 빈 값을 돌려준다. */
	public Optional<AuthUser> parse(String token) {
		try {
			Claims claims = Jwts.parser()
					.verifyWith(key)
					.clock(() -> Date.from(clock.instant()))
					.build()
					.parseSignedClaims(token)
					.getPayload();
			String role = claims.get(ROLE_CLAIM, String.class);
			if (role == null) {
				return Optional.empty();
			}
			return Optional.of(new AuthUser(Long.valueOf(claims.getSubject()), Role.valueOf(role)));
		}
		catch (JwtException | IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	public long accessTokenTtlSeconds() {
		return properties.accessTokenTtl().toSeconds();
	}

}

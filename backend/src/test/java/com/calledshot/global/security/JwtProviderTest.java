package com.calledshot.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;

import org.junit.jupiter.api.Test;

import com.calledshot.support.MutableClock;
import com.calledshot.user.Role;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

class JwtProviderTest {

	private static final String SECRET = "Y2FsbGVkLXNob3QtdGVzdC1zZWNyZXQta2V5LTMyLWJ5dGVzISE=";
	private static final String OTHER_SECRET = "YW5vdGhlci1zZWNyZXQta2V5LWZvci10ZXN0aW5nLW9ubHkhIQ==";

	private final MutableClock clock = new MutableClock(Instant.parse("2026-09-15T11:00:00Z"), ZoneId.of("Asia/Seoul"));

	private JwtProvider provider(String secret) {
		return new JwtProvider(new JwtProperties(secret, Duration.ofMinutes(30), Duration.ofDays(14)), clock);
	}

	@Test
	void createdTokenParsesBack() {
		JwtProvider provider = provider(SECRET);

		String token = provider.createAccessToken(42L, Role.ADMIN);

		assertThat(provider.parse(token)).contains(new AuthUser(42L, Role.ADMIN));
	}

	@Test
	void expiredTokenIsRejected() {
		JwtProvider provider = provider(SECRET);
		String token = provider.createAccessToken(42L, Role.USER);

		clock.advance(Duration.ofMinutes(31));

		assertThat(provider.parse(token)).isEmpty();
	}

	@Test
	void tokenSignedWithOtherSecretIsRejected() {
		String token = provider(OTHER_SECRET).createAccessToken(42L, Role.USER);

		assertThat(provider(SECRET).parse(token)).isEmpty();
	}

	@Test
	void garbageIsRejected() {
		assertThat(provider(SECRET).parse("abc.def.ghi")).isEmpty();
		assertThat(provider(SECRET).parse("")).isEmpty();
	}

	@Test
	void tokenWithoutRoleIsRejected() {
		// 같은 키로 서명됐더라도 role 정보가 없으면 받아들이지 않는다(필터에서 500이 나지 않게).
		String token = Jwts.builder()
				.subject("42")
				.expiration(Date.from(clock.instant().plusSeconds(600)))
				.signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)))
				.compact();

		assertThat(provider(SECRET).parse(token)).isEmpty();
	}

}

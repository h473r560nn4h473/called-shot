package com.calledshot.auth.verification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.calledshot.global.security.SecureTokens;

class ClientKeyTest {

	@Test
	void sameSlash64IsOneClient() {
		// IPv6 사용자는 /64 하나를 통째로 받아 주소를 바꿔 가며 보낼 수 있다
		assertThat(ClientKey.of("2001:db8:1:2::1")).isEqualTo(ClientKey.of("2001:db8:1:2:ffff::9"));
	}

	@Test
	void otherSlash64IsAnotherClient() {
		assertThat(ClientKey.of("2001:db8:1:2::1")).isNotEqualTo(ClientKey.of("2001:db8:1:3::1"));
	}

	@Test
	void ipv4StaysPerAddress() {
		assertThat(ClientKey.of("203.0.113.7")).isNotEqualTo(ClientKey.of("203.0.113.8"))
				.isEqualTo(SecureTokens.sha256Hex("203.0.113.7"));
	}

	@Test
	void ipv4MappedIpv6IsIpv4() {
		assertThat(ClientKey.of("::ffff:203.0.113.7")).isEqualTo(ClientKey.of("203.0.113.7"));
	}

	@Test
	void textThatIsNotAnAddressIsHashedAsIs() {
		// 이름 조회를 하거나 예외를 던지지 않는다
		assertThat(ClientKey.of("zz:not-an-address")).isEqualTo(SecureTokens.sha256Hex("zz:not-an-address"));
		assertThat(ClientKey.of("1:2:3")).isEqualTo(SecureTokens.sha256Hex("1:2:3"));
	}

}

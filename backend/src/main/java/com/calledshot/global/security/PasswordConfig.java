package com.calledshot.global.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 비밀번호 해시 방식. 보안 필터 설정(SecurityConfig)과 나눠 둔다.
 * SecurityConfig 는 소셜 로그인 처리기 → AuthService → PasswordEncoder 를 거쳐 자기 자신을 다시 필요로 하게 되기 때문이다(순환 참조).
 */
@Configuration
public class PasswordConfig {

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}

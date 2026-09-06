package com.calledshot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// 로그인은 직접 만든 JWT 방식으로 처리하므로 스프링이 자동으로 만드는 기본 계정(임시 비밀번호)은 끈다.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class CalledShotApplication {

	public static void main(String[] args) {
		SpringApplication.run(CalledShotApplication.class, args);
	}

}

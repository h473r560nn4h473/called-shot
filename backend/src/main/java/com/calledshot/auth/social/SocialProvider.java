package com.calledshot.auth.social;

import java.util.Locale;

/** 소셜 로그인 제공자. 이름은 OAuth2 설정의 registration id(google·naver·kakao)를 대문자로 바꾼 것이다. */
public enum SocialProvider {

	GOOGLE,
	NAVER,
	KAKAO;

	public static SocialProvider from(String registrationId) {
		for (SocialProvider provider : values()) {
			if (provider.registrationId().equals(registrationId)) {
				return provider;
			}
		}
		throw new IllegalArgumentException("지원하지 않는 소셜 로그인입니다: " + registrationId);
	}

	public String registrationId() {
		return name().toLowerCase(Locale.ROOT);
	}

}

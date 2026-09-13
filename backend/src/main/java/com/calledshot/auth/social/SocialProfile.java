package com.calledshot.auth.social;

import java.util.Map;

/**
 * 소셜 로그인으로 알게 된 "누구인지". 제공자가 주는 회원 고유 ID만 쓰고 이메일·이름 등은 저장하지 않는다.
 * 제공자마다 사용자 정보 응답의 모양이 달라 여기서 한 형태로 맞춘다.
 */
public record SocialProfile(SocialProvider provider, String providerUserId) {

	public static SocialProfile from(String registrationId, Map<String, Object> attributes) {
		SocialProvider provider = SocialProvider.from(registrationId);
		Object id = switch (provider) {
			// 구글: {"sub": "..."} (다른 필드는 생략)
			case GOOGLE -> attributes.get("sub");
			// 네이버: {"response": {"id": "..."}} (resultcode "00" 등 다른 필드는 생략)
			case NAVER -> attributes.get("response") instanceof Map<?, ?> response ? response.get("id") : null;
			// 카카오: {"id": 1234567890} (다른 필드는 생략)
			case KAKAO -> attributes.get("id");
		};
		if (id == null || id.toString().isBlank()) {
			throw new IllegalArgumentException("사용자 정보에 회원 ID가 없습니다: " + registrationId);
		}
		return new SocialProfile(provider, id.toString());
	}

}

package com.calledshot.user.dto;

import java.util.List;

import com.calledshot.auth.social.SocialProvider;
import com.calledshot.user.Role;
import com.calledshot.user.TermsVersion;
import com.calledshot.user.User;

/**
 * profileImageUrl 은 프로필 사진이 없으면 null. hasPassword 가 false 면 소셜 전용 계정(비밀번호 변경 메뉴 없음).
 * socialProviders 는 연동된 소셜 로그인(google·naver·kakao). termsAgreed 가 false 면 약관 동의 화면부터 거쳐야 한다.
 */
public record MeResponse(Long id, String email, String nickname, Role role, String profileImageUrl,
		boolean hasPassword, List<String> socialProviders, boolean termsAgreed) {

	public static MeResponse from(User user, List<SocialProvider> socialProviders) {
		String profileImageUrl = user.getProfileImage() == null ? null : user.getProfileImage().url();
		return new MeResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole(), profileImageUrl,
				user.getPasswordHash() != null,
				socialProviders.stream().map(SocialProvider::registrationId).toList(),
				user.hasAgreedTo(TermsVersion.CURRENT));
	}

}

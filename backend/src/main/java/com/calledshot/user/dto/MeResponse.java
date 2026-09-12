package com.calledshot.user.dto;

import com.calledshot.user.Role;
import com.calledshot.user.User;

/** profileImageUrl 은 프로필 사진이 없으면 null. */
public record MeResponse(Long id, String email, String nickname, Role role, String profileImageUrl) {

	public static MeResponse from(User user) {
		String profileImageUrl = user.getProfileImage() == null ? null : user.getProfileImage().url();
		return new MeResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole(), profileImageUrl);
	}

}

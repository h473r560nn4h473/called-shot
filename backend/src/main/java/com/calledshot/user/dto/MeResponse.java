package com.calledshot.user.dto;

import com.calledshot.user.Role;
import com.calledshot.user.User;

public record MeResponse(Long id, String email, String nickname, Role role) {

	public static MeResponse from(User user) {
		return new MeResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole());
	}

}

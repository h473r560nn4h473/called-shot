package com.calledshot.user.dto;

import com.calledshot.user.User;

public record SignupResponse(Long id, String email, String nickname) {

	public static SignupResponse from(User user) {
		return new SignupResponse(user.getId(), user.getEmail(), user.getNickname());
	}

}

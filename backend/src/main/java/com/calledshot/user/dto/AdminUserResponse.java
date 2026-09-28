package com.calledshot.user.dto;

import java.time.LocalDateTime;

import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserStatus;

/** 관리자 회원 목록의 한 줄. 소셜 로그인만 쓰는 회원은 email 이 null. */
public record AdminUserResponse(Long id, String email, String nickname, Role role, UserStatus status,
		LocalDateTime suspendedUntil, LocalDateTime createdAt) {

	public static AdminUserResponse from(User user) {
		return new AdminUserResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole(),
				user.getStatus(), user.getSuspendedUntil(), user.getCreatedAt());
	}

}

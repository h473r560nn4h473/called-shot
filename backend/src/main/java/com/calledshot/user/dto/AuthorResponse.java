package com.calledshot.user.dto;

import com.calledshot.user.User;
import com.calledshot.user.UserStatus;

/**
 * 글·댓글의 작성자 표시. 닉네임은 보여 줄 때마다 회원에서 읽으므로 닉네임을 바꾸면 예전 글에도 반영된다.
 * 탈퇴한 회원은 누구인지 알 수 없게 id·사진 없이 "탈퇴한 회원"으로 보여 준다.
 */
public record AuthorResponse(Long id, String nickname, String profileImageUrl) {

	public static final String WITHDRAWN_NICKNAME = "소멸한 회원";

	public static AuthorResponse from(User user) {
		if (user.getStatus() == UserStatus.WITHDRAWN) {
			return new AuthorResponse(null, WITHDRAWN_NICKNAME, null);
		}
		String profileImageUrl = user.getProfileImage() == null ? null : user.getProfileImage().url();
		return new AuthorResponse(user.getId(), user.getNickname(), profileImageUrl);
	}

	/** 멘션처럼 이름만 필요할 때. */
	public static String nicknameOf(User user) {
		return user.getStatus() == UserStatus.WITHDRAWN ? WITHDRAWN_NICKNAME : user.getNickname();
	}

}

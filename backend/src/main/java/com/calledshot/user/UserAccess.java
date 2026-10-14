package com.calledshot.user;

import java.time.LocalDateTime;

/** 요청마다 확인하는 회원 상태와 권한(UserAccessCache 에 담아 둔다). */
record UserAccess(UserStatus status, Role role, LocalDateTime suspendedUntil, boolean termsAgreed) {

	/** 없는 회원. 탈퇴한 회원처럼 다룬다. */
	static final UserAccess MISSING = new UserAccess(UserStatus.WITHDRAWN, Role.USER, null, false);

	static UserAccess of(User user) {
		return new UserAccess(user.getStatus(), user.getRole(), user.getSuspendedUntil(),
				user.hasAgreedTo(TermsVersion.CURRENT));
	}

	/** 활동 중이거나 정지 기한이 이미 지났으면(아직 해제 작업 전이어도) 로그인을 인정한다. */
	boolean isActiveAt(LocalDateTime now) {
		return status == UserStatus.ACTIVE
				|| status == UserStatus.SUSPENDED && suspendedUntil != null && !suspendedUntil.isAfter(now);
	}

}

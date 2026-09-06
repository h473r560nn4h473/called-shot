package com.calledshot.global.security;

import com.calledshot.user.Role;

/** 토큰에서 꺼낸 로그인 회원. 컨트롤러에서 @AuthenticationPrincipal 로 받는다. */
public record AuthUser(Long id, Role role) {
}

package com.calledshot.global.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.error.ErrorResponse;

import tools.jackson.databind.ObjectMapper;

/** 로그인은 했지만 권한이 부족한 경우(예: 관리자 전용 API) 공통 에러 JSON(403)을 준다. */
@Component
@RequiredArgsConstructor
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

	private final ObjectMapper objectMapper;

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		ErrorCode code = isPending() ? ErrorCode.TERMS_NOT_AGREED : ErrorCode.FORBIDDEN;
		response.setStatus(code.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(code));
	}

	/** 약관에 동의하기 전이라 막힌 것이면 무엇을 해야 하는지 알려 준다. */
	private static boolean isPending() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getAuthorities().stream()
				.anyMatch(authority -> ("ROLE_" + JwtAuthenticationFilter.PENDING).equals(authority.getAuthority()));
	}

}

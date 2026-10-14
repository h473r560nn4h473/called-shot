package com.calledshot.global.security;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.calledshot.user.UserAccessCache;

/**
 * 요청마다 Authorization: Bearer 토큰을 확인해 유효하면 로그인 상태로 만든다.
 * 토큰이 유효해도 회원이 그 사이 정지·탈퇴했으면 로그인으로 인정하지 않고 권한도 토큰이 아닌 지금 권한을 쓴다.
 * 토큰이 없거나 잘못돼도 여기서 막지 않는다. 공개 API는 비회원으로 통과하고
 * 로그인이 필요한 API는 뒤에서 JsonAuthenticationEntryPoint가 401을 준다.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	/** 약관에 아직 동의하지 않은 회원의 권한 이름 */
	public static final String PENDING = "PENDING";

	private final JwtProvider jwtProvider;
	private final UserAccessCache userAccessCache;

	public JwtAuthenticationFilter(JwtProvider jwtProvider, UserAccessCache userAccessCache) {
		this.jwtProvider = jwtProvider;
		this.userAccessCache = userAccessCache;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(BEARER_PREFIX)) {
			jwtProvider.parse(header.substring(BEARER_PREFIX.length()))
					.flatMap(token -> userAccessCache.activeRole(token.id()).map(role -> new AuthUser(token.id(), role)))
					.ifPresent(authUser -> {
						// 약관에 동의하기 전에는 동의 대기 권한만 준다(회원 전용 요청은 TERMS_NOT_AGREED 로 막힌다)
						String role = userAccessCache.termsAgreed(authUser.id()) ? authUser.role().name() : PENDING;
						var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
						SecurityContextHolder.getContext()
								.setAuthentication(new UsernamePasswordAuthenticationToken(authUser, null, authorities));
					});
		}
		filterChain.doFilter(request, response);
	}

}

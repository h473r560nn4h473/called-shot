package com.calledshot.global.security;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.calledshot.auth.social.DiscardingAuthorizedClientRepository;
import com.calledshot.auth.social.SignedCookieAuthorizationRequestRepository;
import com.calledshot.auth.social.SocialAuthorizationRequests;
import com.calledshot.auth.social.SocialLoginFailureHandler;
import com.calledshot.auth.social.SocialLoginSuccessHandler;
import com.calledshot.user.UserAccessCache;

/**
 * 토큰(JWT) 방식이라 서버 세션·폼 로그인을 쓰지 않는다.
 * CSRF 토큰도 쓰지 않는다. 대부분의 API는 브라우저가 자동으로 붙이지 않는 Authorization 헤더로 인증하고
 * 쿠키로 인증하는 재발급·로그아웃은 Refresh 토큰 쿠키의 SameSite=Strict 덕분에 다른 사이트에서 보낸 요청에 실리지 않는다
 * (SameSite는 같은 "사이트" 기준이라 같은 도메인의 다른 서브도메인은 막지 못한다. 서비스는 한 출처에서만 운영한다).
 * 공개 API를 명시적으로 열어 두고 그 밖의 /api/** 는 로그인을 요구한다(기본 거부).
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

	private final JsonAuthenticationEntryPoint authenticationEntryPoint;
	private final JsonAccessDeniedHandler accessDeniedHandler;
	private final JwtProvider jwtProvider;
	private final UserAccessCache userAccessCache;
	private final SignedCookieAuthorizationRequestRepository authorizationRequestRepository;
	private final ClientRegistrationRepository clientRegistrationRepository;
	private final SocialLoginSuccessHandler socialLoginSuccessHandler;
	private final SocialLoginFailureHandler socialLoginFailureHandler;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.csrf(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				// 필터를 빈(@Component)으로 만들면 서블릿 필터로도 한 번 더 등록되므로 여기서 직접 만들어 넣는다.
				.addFilterBefore(new JwtAuthenticationFilter(jwtProvider, userAccessCache), UsernamePasswordAuthenticationFilter.class)
				// 소셜 로그인: /api/oauth2/authorization/{제공자} 로 시작해 /api/login/oauth2/code/{제공자} 로 돌아온다.
				// loginPage 를 지정해야 스프링 시큐리티의 기본 로그인 화면(/login)이 만들어지지 않는다(로그인 화면은 프론트 담당).
				.oauth2Login(oauth2 -> oauth2
						.loginPage("/login")
						.authorizationEndpoint(endpoint -> endpoint
								.authorizationRequestResolver(SocialAuthorizationRequests.resolver(clientRegistrationRepository))
								.authorizationRequestRepository(authorizationRequestRepository))
						.redirectionEndpoint(endpoint -> endpoint.baseUri("/api/login/oauth2/code/*"))
						.authorizedClientRepository(new DiscardingAuthorizedClientRepository())
						.successHandler(socialLoginSuccessHandler)
						.failureHandler(socialLoginFailureHandler))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.GET,
								"/api/picks", "/api/restaurants/**", "/api/geocode", "/api/users/exists",
								"/api/reviews/*/comments", "/api/posts", "/api/posts/*", "/api/posts/*/comments").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/users",
								"/api/auth/login", "/api/auth/reissue", "/api/auth/logout", "/api/auth/password-reset",
								"/api/auth/email-verifications", "/api/auth/email-verifications/confirm").permitAll()
						.requestMatchers("/api/actuator/health",
								"/api/docs/**", "/api/swagger-ui/**", "/api/swagger-ui.html", "/error").permitAll()
						.requestMatchers("/api/admin/**").hasRole("ADMIN")
						// 관리자는 공지와 관리만 한다. 회원 활동과 계정 변경(서버 명령으로만)은 막는다.
						.requestMatchers(HttpMethod.POST, "/api/reviews/*/comments", "/api/posts/*/votes", "/api/reviews/*/votes",
								"/api/reports", "/api/restaurants/*/reviews", "/api/restaurants/*/menu-submissions",
								"/api/store-reports").hasRole("USER")
						.requestMatchers(HttpMethod.PUT, "/api/reviews/*", "/api/menu-submissions/*",
								"/api/users/me/profile-image").hasRole("USER")
						.requestMatchers(HttpMethod.PATCH, "/api/users/me", "/api/users/me/password").hasRole("USER")
						.requestMatchers(HttpMethod.DELETE, "/api/users/me/profile-image").hasRole("USER")
						// 약관에 동의하지 않은 회원(PENDING)도 동의하지 않기로 하면 소멸할 수 있어야 한다
						.requestMatchers(HttpMethod.DELETE, "/api/users/me").hasAnyRole("USER", "PENDING")
						// 서신·답신 쓰기와 외부 연동은 동의한 회원과 관리자만
						.requestMatchers(HttpMethod.POST, "/api/posts", "/api/posts/images", "/api/posts/*/comments",
								"/api/users/me/social-accounts/**").hasAnyRole("USER", "ADMIN")
						.requestMatchers(HttpMethod.PUT, "/api/posts/*", "/api/comments/*").hasAnyRole("USER", "ADMIN")
						.requestMatchers(HttpMethod.DELETE, "/api/posts/*", "/api/comments/*",
								"/api/users/me/social-accounts/**").hasAnyRole("USER", "ADMIN")
						.requestMatchers("/api/**").authenticated()
						.anyRequest().permitAll());
		return http.build();
	}

}

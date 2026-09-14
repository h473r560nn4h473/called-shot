package com.calledshot.auth.social;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.auth.social.dto.LinkStartResponse;
import com.calledshot.global.security.AuthUser;

/**
 * 마이페이지의 소셜 계정 연동·해제.
 *
 * <p>연동은 브라우저가 제공자 화면으로 이동하는데 이 이동에는 Access 토큰 헤더가 실리지 않아 "누가 연동하는지"를 알 수 없다.
 * 그래서 로그인한 상태의 일반 요청(XHR)으로 연동을 시작한다. 이때 연동할 회원 id를 서명된 인가 요청 쿠키에 넣어 두고
 * 제공자 주소만 돌려준다. 콜백에서 그 쿠키를 읽어 해당 회원에 연결한다. URL에는 토큰·티켓이 실리지 않는다.
 */
@RestController
@RequestMapping("/api/users/me/social-accounts")
public class SocialAccountController {

	private final SocialAccountService socialAccountService;
	private final SignedCookieAuthorizationRequestRepository authorizationRequestRepository;
	private final DefaultOAuth2AuthorizationRequestResolver authorizationRequestResolver;

	public SocialAccountController(SocialAccountService socialAccountService,
			SignedCookieAuthorizationRequestRepository authorizationRequestRepository,
			ClientRegistrationRepository clientRegistrationRepository) {
		this.socialAccountService = socialAccountService;
		this.authorizationRequestRepository = authorizationRequestRepository;
		this.authorizationRequestResolver = new DefaultOAuth2AuthorizationRequestResolver(
				clientRegistrationRepository, "/api/oauth2/authorization");
	}

	@PostMapping("/{provider}/link")
	public LinkStartResponse startLink(@AuthenticationPrincipal AuthUser authUser, @PathVariable String provider,
			HttpServletRequest request, HttpServletResponse response) {
		SocialProvider socialProvider = SocialProvider.fromPath(provider);
		socialAccountService.checkLinkable(authUser.id(), socialProvider);
		OAuth2AuthorizationRequest authorizationRequest = OAuth2AuthorizationRequest
				.from(authorizationRequestResolver.resolve(request, socialProvider.registrationId()))
				.attributes(attributes -> attributes.put(SignedCookieAuthorizationRequestRepository.LINK_USER_ID,
						authUser.id()))
				.build();
		authorizationRequestRepository.saveAuthorizationRequest(authorizationRequest, request, response);
		return new LinkStartResponse(authorizationRequest.getAuthorizationRequestUri());
	}

	@DeleteMapping("/{provider}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unlink(@AuthenticationPrincipal AuthUser authUser, @PathVariable String provider) {
		socialAccountService.unlink(authUser.id(), SocialProvider.fromPath(provider));
	}

}

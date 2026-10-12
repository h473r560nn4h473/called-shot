package com.calledshot.auth.social;

import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;

/**
 * 제공자로 보내는 인가 요청. 로그인과 연동이 같은 것을 쓴다.
 * 구글은 오프라인 접근을 요청해야 Refresh 토큰을 준다(탈퇴·연동 해제 때 구글 쪽 권한을 취소하는 데 쓴다).
 */
public final class SocialAuthorizationRequests {

	public static final String BASE_URI = "/api/oauth2/authorization";

	private SocialAuthorizationRequests() {
	}

	public static OAuth2AuthorizationRequestResolver resolver(ClientRegistrationRepository registrations) {
		DefaultOAuth2AuthorizationRequestResolver resolver = new DefaultOAuth2AuthorizationRequestResolver(registrations, BASE_URI);
		resolver.setAuthorizationRequestCustomizer(builder -> builder.attributes(attributes -> {
			if ("google".equals(attributes.get(OAuth2ParameterNames.REGISTRATION_ID))) {
				builder.additionalParameters(parameters -> parameters.put("access_type", "offline"));
			}
		}));
		return resolver;
	}

}

package com.calledshot.auth.social;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.calledshot.global.security.JwtProperties;

/** 실제 제공자 대신 MockRestServiceServer 가 연결 끊기 요청의 모양을 검사한다. */
class ProviderUnlinkerTest {

	private final ProviderTokenCipher cipher = new ProviderTokenCipher(
			new JwtProperties("dGVzdC1zZWNyZXQta2V5LWZvci1wcm92aWRlci10b2tlbi1jaXBoZXI=", Duration.ofMinutes(30), Duration.ofDays(14)));
	private MockRestServiceServer server;
	private ProviderUnlinker unlinker;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		unlinker = new ProviderUnlinker(builder.build(), new InMemoryClientRegistrationRepository(naver()), cipher, " admin-key ");
	}

	private static ClientRegistration naver() {
		return ClientRegistration.withRegistrationId("naver")
				.clientId("naver-id").clientSecret("naver-secret")
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("{baseUrl}/api/login/oauth2/code/{registrationId}")
				.authorizationUri("https://nid.naver.com/oauth2.0/authorize").tokenUri(ProviderUnlinker.NAVER_TOKEN_URL)
				.build();
	}

	private static ProviderUnlinkRequested event(ProviderUnlinkRequested.Target... targets) {
		return new ProviderUnlinkRequested(List.of(targets));
	}

	@Test
	void kakaoIsUnlinkedWithAdminKeyAndUserId() {
		server.expect(requestTo(ProviderUnlinker.KAKAO_UNLINK_URL))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", "KakaoAK admin-key"))
				.andExpect(content().formDataContains(java.util.Map.of("target_id_type", "user_id", "target_id", "4242")))
				.andRespond(withSuccess("{\"id\":4242}", MediaType.APPLICATION_JSON));

		unlinker.onUnlinked(event(new ProviderUnlinkRequested.Target(SocialProvider.KAKAO, "4242", null)));

		server.verify();
	}

	@Test
	void naverRefreshesThenDeletesTheAccessToken() {
		server.expect(requestTo(ProviderUnlinker.NAVER_TOKEN_URL))
				.andExpect(content().formDataContains(java.util.Map.of("grant_type", "refresh_token", "refresh_token", "nv-refresh",
						"client_id", "naver-id", "client_secret", "naver-secret")))
				.andRespond(withSuccess("{\"access_token\":\"nv-access\",\"token_type\":\"bearer\"}", MediaType.APPLICATION_JSON));
		server.expect(requestTo(ProviderUnlinker.NAVER_TOKEN_URL))
				.andExpect(content().formDataContains(java.util.Map.of("grant_type", "delete", "access_token", "nv-access",
						"service_provider", "NAVER")))
				.andRespond(withSuccess("{\"result\":\"success\"}", MediaType.APPLICATION_JSON));

		unlinker.onUnlinked(event(new ProviderUnlinkRequested.Target(SocialProvider.NAVER, "nv-1", cipher.encrypt("nv-refresh"))));

		server.verify();
	}

	@Test
	void googleRevokesTheRefreshToken() {
		server.expect(requestTo(ProviderUnlinker.GOOGLE_REVOKE_URL))
				.andExpect(content().formDataContains(java.util.Map.of("token", "g-refresh")))
				.andRespond(withSuccess());

		unlinker.onUnlinked(event(new ProviderUnlinkRequested.Target(SocialProvider.GOOGLE, "g-1", cipher.encrypt("g-refresh"))));

		server.verify();
	}

	@Test
	void oneFailureDoesNotStopTheOthersAndMissingTokensAreSkipped() {
		server.expect(requestTo(ProviderUnlinker.KAKAO_UNLINK_URL)).andRespond(withServerError());
		server.expect(requestTo(ProviderUnlinker.GOOGLE_REVOKE_URL)).andRespond(withSuccess());

		unlinker.onUnlinked(event(
				new ProviderUnlinkRequested.Target(SocialProvider.KAKAO, "4242", null),
				// 토큰이 없으면(예전에 연동한 회원) 부르지 않는다
				new ProviderUnlinkRequested.Target(SocialProvider.NAVER, "nv-1", null),
				new ProviderUnlinkRequested.Target(SocialProvider.GOOGLE, "g-1", cipher.encrypt("g-refresh"))));

		server.verify();
	}

}

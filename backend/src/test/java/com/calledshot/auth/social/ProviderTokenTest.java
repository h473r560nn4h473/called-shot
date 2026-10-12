package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import com.calledshot.support.IntegrationTest;

/** 점등할 때 받은 Refresh 토큰을 암호화해 두었다가 소멸하면 제공자 쪽 연결 끊기를 요청한다. */
@RecordApplicationEvents
class ProviderTokenTest extends IntegrationTest {

	// 실제 제공자 서버를 부르지 않도록 바꿔 끼운다. 요청이 나갔는지는 기록된 이벤트로 본다.
	@MockitoBean
	ProviderUnlinker providerUnlinker;

	@Autowired
	ProviderTokenCipher cipher;

	@Autowired
	ApplicationEvents events;

	private String storedToken(String provider, String providerUserId) {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT refresh_token_enc FROM social_account WHERE provider = ? AND provider_user_id = ?",
				String.class, provider, providerUserId);
	}

	@Test
	void naverRefreshTokenIsStoredEncrypted() throws Exception {
		socialLogin("naver", "rt-nv");

		String stored = storedToken("NAVER", "rt-nv");
		assertThat(stored).isNotNull().doesNotContain("refresh-rt-nv");
		assertThat(cipher.decrypt(stored)).isEqualTo("refresh-rt-nv");
	}

	@Test
	void kakaoKeepsNoToken() throws Exception {
		// 카카오는 회원 번호와 Admin 키로 끊으므로 토큰을 둘 까닭이 없다
		socialLogin("kakao", "4242");

		assertThat(storedToken("KAKAO", "4242")).isNull();
	}

	@Test
	void withdrawingAsksToUnlinkEveryProvider() throws Exception {
		String accessToken = accessTokenForSocial("naver", "rt-nv");

		mockMvc.perform(delete("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"confirmation\": \"소멸합니다\"}"))
				.andExpect(status().isNoContent());

		assertThat(events.stream(ProviderUnlinkRequested.class))
				.singleElement()
				.satisfies(event -> assertThat(event.targets()).singleElement().satisfies(target -> {
					assertThat(target.provider()).isEqualTo(SocialProvider.NAVER);
					assertThat(target.providerUserId()).isEqualTo("rt-nv");
					assertThat(cipher.decrypt(target.refreshTokenEnc())).isEqualTo("refresh-rt-nv");
				}));
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_account", Integer.class)).isZero();
	}

}

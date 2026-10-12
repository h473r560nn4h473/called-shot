package com.calledshot.auth.social;

import java.time.Duration;
import java.util.Map;
import java.util.function.Consumer;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 우리 쪽 연결을 지운 뒤(커밋 뒤) 제공자 쪽 연결도 끊는다. 그래야 같은 계정으로 다시 오면 제공자 동의부터 다시 받는다.
 * 카카오는 회원 번호와 Admin 키로 끊고 네이버는 Refresh 토큰으로 받은 Access 토큰을 지워서 끊으며 구글은 Refresh 토큰을 취소해서 끊는다.
 * 사용자를 붙잡지 않도록 따로 돌리고 실패해도 기록만 남긴다(우리 쪽 데이터는 이미 지웠다).
 */
@Slf4j
@Component
public class ProviderUnlinker {

	static final String KAKAO_UNLINK_URL = "https://kapi.kakao.com/v1/user/unlink";
	static final String NAVER_TOKEN_URL = "https://nid.naver.com/oauth2.0/token";
	static final String GOOGLE_REVOKE_URL = "https://oauth2.googleapis.com/revoke";

	private final RestClient http;
	private final ClientRegistrationRepository registrations;
	private final ProviderTokenCipher tokenCipher;
	private final String kakaoAdminKey;

	@Autowired
	public ProviderUnlinker(RestClient.Builder builder, ClientRegistrationRepository registrations,
			ProviderTokenCipher tokenCipher, @Value("${kakao.admin-key:}") String kakaoAdminKey) {
		this(builder.requestFactory(timeouts()).build(), registrations, tokenCipher, kakaoAdminKey);
	}

	/** 테스트는 가짜 제공자 서버에 묶은 RestClient 를 넣는다. */
	ProviderUnlinker(RestClient http, ClientRegistrationRepository registrations, ProviderTokenCipher tokenCipher,
			String kakaoAdminKey) {
		this.http = http;
		this.registrations = registrations;
		this.tokenCipher = tokenCipher;
		// .env 값 끝의 공백은 그대로 읽히므로 헤더에 넣기 전에 걷어 낸다
		this.kakaoAdminKey = kakaoAdminKey == null ? "" : kakaoAdminKey.strip();
	}

	private static SimpleClientHttpRequestFactory timeouts() {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(3));
		requestFactory.setReadTimeout(Duration.ofSeconds(5));
		return requestFactory;
	}

	@Async
	@TransactionalEventListener(fallbackExecution = true)
	public void onUnlinked(ProviderUnlinkRequested event) {
		event.targets().forEach(this::unlink);
	}

	void unlink(ProviderUnlinkRequested.Target target) {
		try {
			switch (target.provider()) {
				case KAKAO -> unlinkKakao(target.providerUserId());
				case NAVER -> withToken(target, this::unlinkNaver);
				case GOOGLE -> withToken(target, this::unlinkGoogle);
			}
		}
		catch (RestClientException e) {
			log.warn("{} 쪽 연결을 끊지 못했습니다: {}", target.provider(), e.getMessage());
		}
	}

	private void unlinkKakao(String providerUserId) {
		if (kakaoAdminKey.isEmpty()) {
			log.warn("KAKAO_ADMIN_KEY 가 비어 있어 카카오 쪽 연결은 끊지 않았습니다.");
			return;
		}
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("target_id_type", "user_id");
		form.add("target_id", providerUserId);
		http.post().uri(KAKAO_UNLINK_URL)
				.header(HttpHeaders.AUTHORIZATION, "KakaoAK " + kakaoAdminKey)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve().toBodilessEntity();
	}

	/** 네이버는 Access 토큰을 지워야 끊긴다. 저장한 Refresh 토큰으로 새 Access 토큰을 받아 지운다. */
	private void unlinkNaver(String refreshToken) {
		ClientRegistration naver = registrations.findByRegistrationId("naver");
		MultiValueMap<String, String> refresh = clientForm(naver);
		refresh.add("grant_type", "refresh_token");
		refresh.add("refresh_token", refreshToken);
		Map<?, ?> issued = http.post().uri(NAVER_TOKEN_URL)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(refresh)
				.retrieve().body(Map.class);
		Object accessToken = issued == null ? null : issued.get("access_token");
		if (accessToken == null) {
			log.warn("네이버가 새 Access 토큰을 주지 않아 연결을 끊지 못했습니다: {}", issued == null ? null : issued.get("error"));
			return;
		}
		MultiValueMap<String, String> delete = clientForm(naver);
		delete.add("grant_type", "delete");
		delete.add("access_token", accessToken.toString());
		delete.add("service_provider", "NAVER");
		http.post().uri(NAVER_TOKEN_URL)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(delete)
				.retrieve().toBodilessEntity();
	}

	private void unlinkGoogle(String refreshToken) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("token", refreshToken);
		http.post().uri(GOOGLE_REVOKE_URL)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve().toBodilessEntity();
	}

	private void withToken(ProviderUnlinkRequested.Target target, Consumer<String> unlink) {
		String refreshToken = target.refreshTokenEnc() == null ? null : tokenCipher.decrypt(target.refreshTokenEnc());
		if (refreshToken == null) {
			log.warn("{} 연결에 저장한 토큰이 없어 제공자 쪽 연결은 끊지 않았습니다.", target.provider());
			return;
		}
		unlink.accept(refreshToken);
	}

	private static MultiValueMap<String, String> clientForm(ClientRegistration registration) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("client_id", registration.getClientId());
		form.add("client_secret", registration.getClientSecret());
		return form;
	}

}

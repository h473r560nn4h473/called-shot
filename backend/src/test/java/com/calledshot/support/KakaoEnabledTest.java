package com.calledshot.support;

import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.calledshot.kakao.KakaoLocalClient;
import com.calledshot.kakao.KakaoPlace;

/** 카카오 키가 있는 상태(연동 켜짐)의 테스트. 실제 카카오 대신 KakaoLocalClient를 가짜로 바꿔 둔다. */
@TestPropertySource(properties = "kakao.rest-api-key=test-key")
public abstract class KakaoEnabledTest extends IntegrationTest {

	@MockitoBean
	protected KakaoLocalClient kakaoLocalClient;

	protected KakaoPlace place(String name, double lat, double lng) {
		return new KakaoPlace(name, lat, lng);
	}

}

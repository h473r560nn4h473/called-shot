package com.calledshot.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.calledshot.kakao.KakaoProperties;

/** 개발 PC에 KAKAO_REST_API_KEY 환경변수가 있어도 키 없는 테스트가 실제 카카오를 부르지 않아야 한다. */
class KakaoKeyIsolationTest extends IntegrationTest {

	@Autowired
	KakaoProperties kakaoProperties;

	@Test
	void kakaoIsDisabledInDefaultTests() {
		assertThat(kakaoProperties.enabled()).isFalse();
	}

}

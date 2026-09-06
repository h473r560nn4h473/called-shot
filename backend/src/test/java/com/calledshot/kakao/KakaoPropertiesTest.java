package com.calledshot.kakao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KakaoPropertiesTest {

	private static final String BASE_URL = "https://dapi.kakao.com";

	@Test
	void enabledOnlyWithKey() {
		assertThat(new KakaoProperties(null, BASE_URL).enabled()).isFalse();
		assertThat(new KakaoProperties("", BASE_URL).enabled()).isFalse();
		assertThat(new KakaoProperties("  ", BASE_URL).enabled()).isFalse();
		assertThat(new KakaoProperties("abc", BASE_URL).enabled()).isTrue();
	}

	@Test
	void keyIsTrimmed() {
		// .env 파일 값 끝에 공백이 남아 있어도 인증 헤더가 깨지지 않게 한다.
		assertThat(new KakaoProperties(" abc \t", BASE_URL).restApiKey()).isEqualTo("abc");
	}

}

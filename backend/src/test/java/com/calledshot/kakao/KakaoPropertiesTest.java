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

}

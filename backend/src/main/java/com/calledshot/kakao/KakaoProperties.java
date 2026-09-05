package com.calledshot.kakao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 kakao.* 설정. 키가 비어 있으면 주소 찾기(주소·장소 이름 → 좌표)를 끈다. */
@ConfigurationProperties(prefix = "kakao")
public record KakaoProperties(String restApiKey, String baseUrl) {

	public boolean enabled() {
		return restApiKey != null && !restApiKey.isBlank();
	}

}

package com.calledshot.publicdata;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 public-data.* 설정. 인증키는 공공데이터포털의 디코딩 키를 쓴다. */
@ConfigurationProperties(prefix = "public-data")
public record PublicDataProperties(String baseUrl, String serviceKey) {

	// .env 파일 값 끝의 공백·탭은 그대로 읽히므로 잘라 둔다.
	public PublicDataProperties {
		serviceKey = serviceKey == null ? null : serviceKey.strip();
	}

	public boolean enabled() {
		return serviceKey != null && !serviceKey.isBlank();
	}

}

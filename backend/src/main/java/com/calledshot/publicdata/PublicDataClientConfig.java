package com.calledshot.publicdata;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class PublicDataClientConfig {

	/** 주소만 설정한다. 테스트는 이 결과에 가짜 서버를 연결해 같은 설정을 검증한다. */
	static RestClient.Builder configure(RestClient.Builder builder, PublicDataProperties properties) {
		return builder.baseUrl(properties.baseUrl());
	}

	/** 한 쪽(1000건) 응답이 커서 읽기 시간을 넉넉히 둔다. */
	@Bean
	RestClient publicDataRestClient(RestClient.Builder builder, PublicDataProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(3));
		requestFactory.setReadTimeout(Duration.ofSeconds(10));
		return configure(builder.clone(), properties)
				.requestFactory(requestFactory)
				.build();
	}

}

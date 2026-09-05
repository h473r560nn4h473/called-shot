package com.calledshot.kakao;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class KakaoClientConfig {

	/** 주소와 인증 헤더만 설정한다. 테스트는 이 결과에 가짜 서버를 연결해 같은 설정을 검증한다. */
	static RestClient.Builder configure(RestClient.Builder builder, KakaoProperties properties) {
		return builder
				.baseUrl(properties.baseUrl())
				.defaultHeader(HttpHeaders.AUTHORIZATION, "KakaoAK " + properties.restApiKey());
	}

	/** 카카오가 느리거나 응답하지 않을 때 요청이 무한정 기다리지 않도록 타임아웃을 건다. */
	@Bean
	RestClient kakaoRestClient(RestClient.Builder builder, KakaoProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(3));
		requestFactory.setReadTimeout(Duration.ofSeconds(5));
		return configure(builder.clone(), properties)
				.requestFactory(requestFactory)
				.build();
	}

}

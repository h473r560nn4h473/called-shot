package com.calledshot.kakao;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;

import com.calledshot.global.geo.GeoPoint;

/**
 * 카카오 로컬 API 로 주소·장소 이름을 좌표로 바꾼다. 결과는 저장하지 않는다. HTTP 호출 실패(오류 응답·연결 실패·타임아웃)와 예상과 다른 응답 형식은
 * KakaoApiException 하나로 알리고 원인은 서버 로그에 남긴다(잘못된 키나 권한 문제를 장애와 구분하기 위해).
 */
@Slf4j
@Component
public class KakaoLocalClient {

	private final RestClient restClient;

	public KakaoLocalClient(RestClient kakaoRestClient) {
		this.restClient = kakaoRestClient;
	}

	/** 주소를 좌표로 바꾼다. 일치하는 주소가 없으면 빈 값. */
	public Optional<GeoPoint> findAddress(String query) {
		return call(() -> documents(get(uri -> uri.path("/v2/local/search/address.json")
				.queryParam("query", "{query}")
				.build(query)))
				.stream()
				.findFirst()
				.map(document -> new GeoPoint(Double.parseDouble(document.y()), Double.parseDouble(document.x()))));
	}

	/**
	 * 장소 이름(역·건물 등)으로 검색한 첫 결과.
	 * 사용자 입력은 URI 변수({query})로 넘겨야 + { } 같은 문자까지 빠짐없이 인코딩된다.
	 */
	public Optional<KakaoPlace> findPlace(String query) {
		return call(() -> documents(get(uri -> uri.path("/v2/local/search/keyword.json")
				.queryParam("query", "{query}")
				.queryParam("size", 1)
				.build(query)))
				.stream()
				.findFirst()
				.map(KakaoPlace::from));
	}

	private KakaoSearchResponse get(Function<UriBuilder, URI> uri) {
		KakaoSearchResponse response = restClient.get().uri(uri).retrieve().body(KakaoSearchResponse.class);
		if (response == null) {
			throw new IllegalStateException("응답 본문이 비어 있음");
		}
		return response;
	}

	private List<KakaoSearchResponse.Document> documents(KakaoSearchResponse response) {
		if (response.documents() == null) {
			throw new IllegalStateException("documents 없음");
		}
		return response.documents();
	}

	private <T> T call(Supplier<T> request) {
		try {
			return request.get();
		}
		catch (RestClientResponseException e) {
			// 401은 키 문제이고 403은 카카오 앱에서 지도·로컬 기능을 켜지 않은 경우가 많다.
			throw fail("카카오 로컬 API 호출 실패: " + e.getStatusCode().value() + " " + e.getStatusText(), e);
		}
		catch (RestClientException e) {
			throw fail("카카오 로컬 API 호출 실패: " + e.getMessage(), e);
		}
		catch (IllegalStateException | NumberFormatException e) {
			// 빈 본문·빠진 필드·숫자가 아닌 좌표 등 응답을 해석할 수 없는 경우
			throw fail("카카오 응답 형식 오류: " + e.getMessage(), e);
		}
	}

	private KakaoApiException fail(String message, Exception cause) {
		log.warn(message);
		return new KakaoApiException(message, cause);
	}

}

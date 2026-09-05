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
import org.springframework.web.util.UriBuilder;

import com.calledshot.global.geo.GeoPoint;

/** 카카오 로컬 API 로 주소·장소 이름을 좌표로 바꾼다. 결과는 저장하지 않는다. 호출 실패는 KakaoApiException 으로 알린다. */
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
		return restClient.get().uri(uri).retrieve().body(KakaoSearchResponse.class);
	}

	private List<KakaoSearchResponse.Document> documents(KakaoSearchResponse response) {
		return response.documents();
	}

	private <T> T call(Supplier<T> request) {
		try {
			return request.get();
		}
		catch (RestClientException e) {
			throw fail("카카오 로컬 API 호출 실패: " + e.getMessage(), e);
		}
	}

	private KakaoApiException fail(String message, Exception cause) {
		log.warn(message);
		return new KakaoApiException(message, cause);
	}

}

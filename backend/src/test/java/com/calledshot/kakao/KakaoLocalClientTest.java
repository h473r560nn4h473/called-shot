package com.calledshot.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;

import com.calledshot.global.geo.GeoPoint;

/** 실제 카카오 서버 대신 MockRestServiceServer가 요청을 검사하고 정해둔 응답을 돌려준다. */
class KakaoLocalClientTest {

	private static final String KEYWORD_URL = "https://dapi.kakao.com/v2/local/search/keyword.json";
	private static final String ADDRESS_URL = "https://dapi.kakao.com/v2/local/search/address.json";

	private static final String ONE_ADDRESS = """
			{"meta": {"is_end": true},
			 "documents": [{"address_name": "서울 영등포구 문래동6가 57", "x": "126.8863", "y": "37.5178"}]}
			""";

	private static final String TWO_PLACES = """
			{
			  "meta": {"total_count": 2, "pageable_count": 2, "is_end": true},
			  "documents": [
			    {"id": "26338954", "place_name": "문래역 2호선", "x": "126.8947", "y": "37.5180"},
			    {"id": "11223344", "place_name": "문래동 주민센터", "x": "126.8850", "y": "37.5170"}
			  ]
			}
			""";

	private static final String EMPTY = "{\"meta\": {\"is_end\": true}, \"documents\": []}";

	private MockRestServiceServer server;
	private KakaoLocalClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = KakaoClientConfig.configure(RestClient.builder(),
				new KakaoProperties("test-key", "https://dapi.kakao.com"));
		server = MockRestServiceServer.bindTo(builder).build();
		client = new KakaoLocalClient(builder.build());
	}

	@Test
	void findAddressSendsKeyAndReturnsFirstDocument() {
		server.expect(requestTo(startsWith(ADDRESS_URL)))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "KakaoAK test-key"))
				.andExpect(queryParam("query", UriUtils.encode("서울 영등포구 선유로9길 30", StandardCharsets.UTF_8)))
				.andRespond(withSuccess(ONE_ADDRESS, MediaType.APPLICATION_JSON));

		assertThat(client.findAddress("서울 영등포구 선유로9길 30")).contains(new GeoPoint(37.5178, 126.8863));
		server.verify();
	}

	@Test
	void findAddressEmptyWhenNoDocuments() {
		server.expect(requestTo(startsWith(ADDRESS_URL))).andRespond(withSuccess(EMPTY, MediaType.APPLICATION_JSON));

		assertThat(client.findAddress("없는 주소")).isEmpty();
	}

	@Test
	void findPlaceReturnsFirstKeywordResult() {
		server.expect(requestTo(startsWith(KEYWORD_URL)))
				.andExpect(queryParam("query", UriUtils.encode("문래", StandardCharsets.UTF_8)))
				.andExpect(queryParam("size", "1"))
				.andRespond(withSuccess(TWO_PLACES, MediaType.APPLICATION_JSON));

		assertThat(client.findPlace("문래")).contains(new KakaoPlace("문래역 2호선", 37.5180, 126.8947));
	}

	@Test
	void specialCharactersInKeywordAreEncodedStrictly() {
		server.expect(requestTo(startsWith(KEYWORD_URL)))
				.andExpect(queryParam("query", "a%2Bb%20%7Bx%7D"))
				.andRespond(withSuccess(TWO_PLACES, MediaType.APPLICATION_JSON));

		client.findPlace("a+b {x}");

		server.verify();
	}

	@Test
	void specialCharactersInAddressAreEncodedStrictly() {
		server.expect(requestTo(startsWith(ADDRESS_URL)))
				.andExpect(queryParam("query", "%7Bx%7D%2B1"))
				.andRespond(withSuccess(EMPTY, MediaType.APPLICATION_JSON));

		assertThat(client.findAddress("{x}+1")).isEmpty();
		server.verify();
	}

	@Test
	void serverErrorBecomesKakaoApiException() {
		server.expect(requestTo(startsWith(ADDRESS_URL))).andRespond(withServerError());

		assertThatThrownBy(() -> client.findAddress("주소")).isInstanceOf(KakaoApiException.class);
	}

	@Test
	void unauthorizedBecomesKakaoApiException() {
		server.expect(requestTo(startsWith(ADDRESS_URL))).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

		assertThatThrownBy(() -> client.findAddress("주소")).isInstanceOf(KakaoApiException.class);
	}

	@Test
	void ioFailureBecomesKakaoApiException() {
		server.expect(requestTo(startsWith(ADDRESS_URL)))
				.andRespond(withException(new SocketTimeoutException("Read timed out")));

		assertThatThrownBy(() -> client.findAddress("주소")).isInstanceOf(KakaoApiException.class);
	}

	@Test
	void failureMessageIncludesStatus() {
		server.expect(requestTo(startsWith(ADDRESS_URL))).andRespond(withStatus(HttpStatus.FORBIDDEN));

		assertThatThrownBy(() -> client.findAddress("주소"))
				.isInstanceOf(KakaoApiException.class)
				.hasMessageContaining("403");
	}

	@Test
	void emptyBodyBecomesKakaoApiException() {
		server.expect(requestTo(startsWith(ADDRESS_URL))).andRespond(withSuccess("", MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.findAddress("주소")).isInstanceOf(KakaoApiException.class);
	}

	@Test
	void missingDocumentsBecomesKakaoApiException() {
		server.expect(requestTo(startsWith(KEYWORD_URL)))
				.andRespond(withSuccess("{\"meta\": {\"is_end\": true}}", MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.findPlace("문래")).isInstanceOf(KakaoApiException.class);
	}

	@Test
	void blankCoordinateBecomesKakaoApiException() {
		server.expect(requestTo(startsWith(ADDRESS_URL)))
				.andRespond(withSuccess("""
						{"meta": {"is_end": true}, "documents": [{"address_name": "주소", "x": "", "y": "37.5"}]}
						""", MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.findAddress("주소")).isInstanceOf(KakaoApiException.class);
	}

}

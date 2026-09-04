package com.calledshot.publicdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** 실제 공공데이터 서버 대신 MockRestServiceServer 가 요청을 검사하고 저장해 둔 실제 응답을 돌려준다. */
class PublicDataClientTest {

	private static final String URL = "https://apis.data.go.kr/B553077/api/open/sdsc2/storeListInDong";
	// 디코딩 키에는 + 와 / 와 = 가 들어 있어 쿼리에 넣을 때 인코딩돼야 한다.
	private static final String KEY = "a+b/c==";

	private MockRestServiceServer server;
	private PublicDataClient client;

	@BeforeEach
	void setUp() {
		PublicDataProperties properties = new PublicDataProperties("https://apis.data.go.kr/B553077/api/open/sdsc2", KEY);
		RestClient.Builder builder = PublicDataClientConfig.configure(RestClient.builder(), properties);
		server = MockRestServiceServer.bindTo(builder).build();
		client = new PublicDataClient(builder.build(), properties);
	}

	private static String fixture(String name) throws IOException {
		return new ClassPathResource("publicdata/" + name).getContentAsString(StandardCharsets.UTF_8);
	}

	@Test
	void fetchParsesRowsAndTotal() throws IOException {
		server.expect(requestTo(startsWith(URL)))
				.andRespond(withSuccess(fixture("store-page.json"), MediaType.APPLICATION_JSON));

		StorePage page = client.fetch("11", StoreKind.FOOD, 1);

		assertThat(page.totalCount()).isEqualTo(137173);
		assertThat(page.pageNo()).isEqualTo(1);
		assertThat(page.baseYearMonth()).isEqualTo("202609");
		assertThat(page.rows()).hasSize(2);
		StoreRow cafe = page.rows().get(0);
		assertThat(cafe.sourceId()).isEqualTo("MA010120220800000302");
		assertThat(cafe.name()).isEqualTo("한옥");
		assertThat(cafe.branchName()).isNull();
		assertThat(cafe.largeCode()).isEqualTo("I2");
		assertThat(cafe.middleCode()).isEqualTo("I212");
		assertThat(cafe.smallCode()).isEqualTo("I21201");
		assertThat(cafe.categoryName()).isEqualTo("음식 › 비알코올 › 카페");
		assertThat(cafe.address()).isEqualTo("서울특별시 종로구 관훈동 64");
		assertThat(cafe.roadAddress()).startsWith("서울특별시 종로구 인사동12길");
		assertThat(cafe.lat()).isEqualTo(37.5746007432997);
		assertThat(cafe.lng()).isEqualTo(126.984796926015);
	}

	@Test
	void requestCarriesFilterForFood() {
		server.expect(requestTo(startsWith(URL)))
				.andExpect(method(HttpMethod.GET))
				.andExpect(queryParam("serviceKey", "a%2Bb%2Fc%3D%3D"))
				.andExpect(queryParam("divId", "ctprvnCd"))
				.andExpect(queryParam("key", "11"))
				.andExpect(queryParam("indsLclsCd", "I2"))
				.andExpect(queryParam("numOfRows", "1000"))
				.andExpect(queryParam("pageNo", "3"))
				.andExpect(queryParam("type", "json"))
				.andRespond(withSuccess(emptyBody(), MediaType.APPLICATION_JSON));

		client.fetch("11", StoreKind.FOOD, 3);

		server.verify();
	}

	@Test
	void requestCarriesFilterForConvenience() {
		server.expect(requestTo(startsWith(URL)))
				.andExpect(queryParam("indsSclsCd", "G20405"))
				.andRespond(withSuccess(emptyBody(), MediaType.APPLICATION_JSON));

		client.fetch("26", StoreKind.CONVENIENCE, 1);

		server.verify();
	}

	@Test
	void noDataPageHasNoRows() throws IOException {
		server.expect(requestTo(startsWith(URL)))
				.andRespond(withSuccess(fixture("store-page-empty.json"), MediaType.APPLICATION_JSON));

		StorePage page = client.fetch("11", StoreKind.FOOD, 99999);

		assertThat(page.rows()).isEmpty();
		assertThat(page.totalCount()).isZero();
	}

	@Test
	void errorResultCodeBecomesException() throws IOException {
		server.expect(requestTo(startsWith(URL)))
				.andRespond(withSuccess(fixture("store-error.json"), MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1))
				.isInstanceOf(PublicDataApiException.class)
				.hasMessageContaining("22");
	}

	@Test
	void xmlErrorBodyBecomesException() {
		server.expect(requestTo(startsWith(URL)))
				.andRespond(withSuccess("""
						<OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>
						<returnReasonCode>22</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>
						""", MediaType.TEXT_XML));

		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1)).isInstanceOf(PublicDataApiException.class);
	}

	@Test
	void missingHeaderBecomesException() {
		server.expect(requestTo(startsWith(URL))).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1)).isInstanceOf(PublicDataApiException.class);
	}

	@Test
	void rejectedKeyOrUsageLimitIsNotRetried() throws IOException {
		server.expect(requestTo(startsWith(URL))).andRespond(withStatus(HttpStatus.FORBIDDEN));
		server.expect(requestTo(startsWith(URL)))
				.andRespond(withSuccess(fixture("store-error.json"), MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1))
				.isInstanceOfSatisfying(PublicDataApiException.class, e -> assertThat(e.retryable()).isFalse());
		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1))
				.isInstanceOfSatisfying(PublicDataApiException.class, e -> assertThat(e.retryable()).isFalse());
	}

	@Test
	void serverErrorBecomesException() {
		server.expect(requestTo(startsWith(URL))).andRespond(withServerError());

		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1))
				.isInstanceOf(PublicDataApiException.class)
				.hasMessageContaining("500")
				.isInstanceOfSatisfying(PublicDataApiException.class, e -> assertThat(e.retryable()).isTrue());
	}

	@Test
	void ioFailureMessageDoesNotRevealKey() {
		server.expect(requestTo(startsWith(URL)))
				.andRespond(withException(new SocketTimeoutException("Read timed out")));

		assertThatThrownBy(() -> client.fetch("11", StoreKind.FOOD, 1))
				.isInstanceOf(PublicDataApiException.class)
				.satisfies(e -> {
					assertThat(e.getMessage()).doesNotContain("serviceKey").doesNotContain("a%2Bb");
					assertThat(e.getCause()).isInstanceOf(SocketTimeoutException.class);
				});
	}

	private static String emptyBody() {
		return """
				{"header": {"resultCode": "00", "resultMsg": "NORMAL SERVICE", "stdrYm": "202609"},
				 "body": {"items": [], "pageNo": 1, "totalCount": 0}}
				""";
	}

}

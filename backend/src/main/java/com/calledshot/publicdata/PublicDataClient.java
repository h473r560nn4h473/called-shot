package com.calledshot.publicdata;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 소상공인시장진흥공단 상가(상권)정보 API 에서 시·도 단위로 가게를 한 쪽(1000건)씩 받는다.
 * 실패는 PublicDataApiException 하나로 알린다. 요청 주소에 인증키가 들어 있으므로 주소가 담긴 메시지는 남기지 않는다.
 */
@Slf4j
@Component
public class PublicDataClient {

	static final int PAGE_SIZE = 1000;

	private static final String OK = "00";
	// 마지막 쪽을 넘기거나 자료가 없는 시·도를 부르면 이 코드가 온다.
	private static final String NO_DATA = "03";
	// 서비스 접근 거부·하루 사용 한도 넘음·등록되지 않은 키·기한 지난 키·등록되지 않은 IP. 다시 불러도 같다.
	private static final Set<String> NOT_RETRYABLE = Set.of("20", "22", "30", "31", "32");

	private final RestClient restClient;
	private final PublicDataProperties properties;

	public PublicDataClient(RestClient publicDataRestClient, PublicDataProperties properties) {
		this.restClient = publicDataRestClient;
		this.properties = properties;
	}

	/** provinceCode 는 시도코드(예: 서울 11). 키는 URI 변수로 넘겨야 + / = 같은 문자까지 인코딩된다. */
	public StorePage fetch(String provinceCode, StoreKind kind, int pageNo) {
		StoreListResponse response = call(() -> restClient.get()
				.uri(uri -> uri.path("/storeListInDong")
						.queryParam("serviceKey", "{serviceKey}")
						.queryParam("divId", "ctprvnCd")
						.queryParam("key", provinceCode)
						.queryParam(kind.filterParam(), kind.filterCode())
						.queryParam("numOfRows", PAGE_SIZE)
						.queryParam("pageNo", pageNo)
						.queryParam("type", "json")
						.build(properties.serviceKey()))
				.retrieve()
				.body(StoreListResponse.class));
		return toPage(response, pageNo);
	}

	private StorePage toPage(StoreListResponse response, int pageNo) {
		if (response == null || response.header() == null) {
			throw fail("상가정보 응답 형식 오류: header 없음", null);
		}
		String code = response.header().resultCode();
		if (NO_DATA.equals(code)) {
			return new StorePage(List.of(), pageNo, 0, response.header().stdrYm());
		}
		if (!OK.equals(code)) {
			throw fail("상가정보 API 오류: " + code + " " + response.header().resultMsg(), null,
					!NOT_RETRYABLE.contains(code));
		}
		StoreListResponse.Body body = response.body();
		if (body == null || body.items() == null || body.totalCount() == null) {
			throw fail("상가정보 응답 형식 오류: body 없음", null);
		}
		List<StoreRow> rows = body.items().stream().map(PublicDataClient::toRow).toList();
		return new StorePage(rows, pageNo, body.totalCount(), response.header().stdrYm());
	}

	private static StoreRow toRow(StoreListResponse.Item item) {
		String categoryName = Stream.of(item.indsLclsNm(), item.indsMclsNm(), item.indsSclsNm())
				.map(PublicDataClient::blankToNull)
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" › "));
		return new StoreRow(
				blankToNull(item.bizesId()),
				blankToNull(item.bizesNm()),
				blankToNull(item.brchNm()),
				item.indsLclsCd(),
				item.indsMclsCd(),
				item.indsSclsCd(),
				categoryName,
				blankToNull(item.lnoAdr()),
				blankToNull(item.rdnmAdr()),
				item.lat(),
				item.lon());
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private <T> T call(Supplier<T> request) {
		try {
			return request.get();
		}
		catch (RestClientResponseException e) {
			// 키가 틀리면 401·403 이 온다.
			int status = e.getStatusCode().value();
			throw fail("상가정보 API 호출 실패: " + status + " " + e.getStatusText(), null, status != 401 && status != 403);
		}
		catch (RestClientException e) {
			// 연결 실패 메시지에는 요청 주소(인증키 포함)가 들어 있어 그 안쪽 원인만 남긴다.
			Throwable cause = e.getMostSpecificCause();
			throw fail("상가정보 API 호출 실패: " + cause.getClass().getSimpleName() + " " + cause.getMessage(), cause);
		}
	}

	private PublicDataApiException fail(String message, Throwable cause) {
		return fail(message, cause, true);
	}

	private PublicDataApiException fail(String message, Throwable cause, boolean retryable) {
		log.warn(message);
		return new PublicDataApiException(message, cause, retryable);
	}

}

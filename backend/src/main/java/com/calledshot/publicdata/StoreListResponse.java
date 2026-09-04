package com.calledshot.publicdata;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** 상가업소 목록 응답 JSON 형태. 쓰지 않는 필드는 무시한다. */
@JsonIgnoreProperties(ignoreUnknown = true)
record StoreListResponse(Header header, Body body) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Header(String resultCode, String resultMsg, String stdrYm) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Body(List<Item> items, Integer pageNo, Integer totalCount) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Item(
			String bizesId,
			String bizesNm,
			String brchNm,
			String indsLclsCd,
			String indsLclsNm,
			String indsMclsCd,
			String indsMclsNm,
			String indsSclsCd,
			String indsSclsNm,
			String lnoAdr,
			String rdnmAdr,
			Double lon,
			Double lat) {
	}

}

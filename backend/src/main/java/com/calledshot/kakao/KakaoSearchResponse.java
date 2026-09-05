package com.calledshot.kakao;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 카카오 로컬 API 응답 JSON 형태. 쓰지 않는 필드는 무시한다. */
@JsonIgnoreProperties(ignoreUnknown = true)
record KakaoSearchResponse(List<Document> documents) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Document(@JsonProperty("place_name") String placeName, String x, String y) {
	}

}

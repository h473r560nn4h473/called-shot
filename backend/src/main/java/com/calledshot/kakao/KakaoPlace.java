package com.calledshot.kakao;

/** 장소 이름 검색 결과 한 건. 화면에 보여 줄 이름과 좌표만 쓴다. */
public record KakaoPlace(String name, double lat, double lng) {

	static KakaoPlace from(KakaoSearchResponse.Document document) {
		return new KakaoPlace(document.placeName(), Double.parseDouble(document.y()), Double.parseDouble(document.x()));
	}

}

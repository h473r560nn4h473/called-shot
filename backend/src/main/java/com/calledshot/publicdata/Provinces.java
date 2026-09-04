package com.calledshot.publicdata;

import java.util.List;

/**
 * 상가정보의 시도코드. 같은 API 의 시도 목록(baroApi·resId=dong·catId=mega)에서 받은 값이며
 * 행정구역이 바뀌면 그 목록을 다시 보고 고친다.
 */
public final class Provinces {

	public static final List<String> ALL = List.of(
			"11", // 서울특별시
			"26", // 부산광역시
			"27", // 대구광역시
			"28", // 인천광역시
			"30", // 대전광역시
			"31", // 울산광역시
			"36", // 세종특별자치시
			"41", // 경기도
			"43", // 충청북도
			"44", // 충청남도
			"47", // 경상북도
			"48", // 경상남도
			"50", // 제주특별자치도
			"51", // 강원특별자치도
			"52", // 전북특별자치도
			"12"); // 전남광주통합특별시

	private Provinces() {
	}

}

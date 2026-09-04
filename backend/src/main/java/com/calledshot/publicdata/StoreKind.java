package com.calledshot.publicdata;

/** 가져오는 업종 묶음. 음식은 대분류로 거르고 편의점은 소분류로 거른다. */
public enum StoreKind {

	FOOD("indsLclsCd", "I2"),
	CONVENIENCE("indsSclsCd", "G20405");

	private final String filterParam;
	private final String filterCode;

	StoreKind(String filterParam, String filterCode) {
		this.filterParam = filterParam;
		this.filterCode = filterCode;
	}

	String filterParam() {
		return filterParam;
	}

	String filterCode() {
		return filterCode;
	}

}

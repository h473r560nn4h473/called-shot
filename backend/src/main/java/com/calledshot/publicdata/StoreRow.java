package com.calledshot.publicdata;

/** 상가정보 한 건. 지점명·주소의 빈 문자열은 null 로 바꿔 둔다. 좌표가 없는 행도 있다. */
public record StoreRow(
		String sourceId,
		String name,
		String branchName,
		String largeCode,
		String middleCode,
		String smallCode,
		String categoryName,
		String address,
		String roadAddress,
		Double lat,
		Double lng) {

	/** 지점명이 있으면 "상호 지점명"으로 잇는다. */
	public String fullName() {
		return branchName == null ? name : name + " " + branchName;
	}

}

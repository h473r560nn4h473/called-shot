package com.calledshot.storereport;

/** 가게 제보의 종류. */
public enum StoreReportType {

	/** 목록에 없는 새 가게. */
	NEW,

	/** 문을 닫은 가게. 증거 사진이 있어야 한다. */
	CLOSURE,

	/** 이름·종류·주소가 바뀐 가게. */
	UPDATE

}

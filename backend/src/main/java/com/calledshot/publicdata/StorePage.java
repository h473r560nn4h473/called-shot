package com.calledshot.publicdata;

import java.util.List;

/** 한 쪽의 결과. totalCount 는 그 시·도·업종의 전체 건수이고 baseYearMonth 는 자료의 기준 연월(예: 202609)이다. */
public record StorePage(List<StoreRow> rows, int pageNo, int totalCount, String baseYearMonth) {
}

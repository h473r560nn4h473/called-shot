package com.calledshot.publicdata;

import java.util.List;

/**
 * 한 번 가져오기를 돌린 결과. skipped 는 이름·좌표가 없거나 음식점이 아니어서 버린 행이고
 * fallback 은 표에 없는 음식 업종이라 기타로 둔 행. failedProvinces 는 끝내 받지 못한 시도코드.
 */
public record ImportSummary(int inserted, int updated, int skipped, int fallback, List<String> failedProvinces) {
}

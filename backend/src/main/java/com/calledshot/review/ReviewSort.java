package com.calledshot.review;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/** 리뷰 목록 정렬. latest: 최신순. recommended: (추천 - 비추천) 많은 순이고 같으면 최신순. */
public enum ReviewSort {

	LATEST,
	RECOMMENDED;

	public static ReviewSort from(String value) {
		return switch (value) {
			case "latest" -> LATEST;
			case "recommended" -> RECOMMENDED;
			default -> throw new BusinessException(ErrorCode.INVALID_INPUT, "정렬은 latest 또는 recommended 입니다.");
		};
	}

}

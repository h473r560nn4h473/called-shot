package com.calledshot.menu.submission.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 메뉴판 사진에 있는 메뉴들. 사진은 같은 요청의 file 파트로 따로 받는다. */
public record MenuSubmissionRequest(
		@NotEmpty(message = "메뉴를 하나 이상 입력해 주세요.")
		@Size(max = 30, message = "한 번에 30개까지 신청할 수 있습니다.")
		List<@NotNull(message = "빈 메뉴가 있습니다.") @Valid MenuItemRequest> items) {
}

package com.calledshot.review.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** updatedAt 은 관리자가 화면에서 본 리뷰의 수정 시각(대기열 응답의 review.updatedAt 그대로). */
public record RejectRequest(
		@NotBlank(message = "반려 사유를 입력해 주세요.")
		@Size(max = 200, message = "반려 사유는 200자 이하로 입력해 주세요.")
		String reason,

		@NotNull(message = "확인한 리뷰의 수정 시각이 필요합니다.")
		LocalDateTime updatedAt) {
}

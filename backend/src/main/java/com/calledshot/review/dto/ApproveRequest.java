package com.calledshot.review.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;

/**
 * updatedAt 은 관리자가 화면에서 본 리뷰의 수정 시각(대기열 응답의 review.updatedAt 그대로).
 * 그 사이 작성자가 리뷰를 고쳤으면 보지 않은 내용을 승인하지 않도록 거절한다.
 */
public record ApproveRequest(
		@NotNull(message = "확인한 리뷰의 수정 시각이 필요합니다.")
		LocalDateTime updatedAt) {
}

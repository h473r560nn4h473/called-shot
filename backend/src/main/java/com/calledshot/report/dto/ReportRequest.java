package com.calledshot.report.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.calledshot.report.ReportReason;
import com.calledshot.moderation.ModerationTargetType;

/** detail 은 reason 이 OTHER 일 때 필수. */
public record ReportRequest(
		@NotNull(message = "신고 대상을 골라 주세요.") ModerationTargetType targetType,
		@NotNull(message = "신고 대상을 골라 주세요.") Long targetId,
		@NotNull(message = "신고 사유를 골라 주세요.") ReportReason reason,
		@Size(max = 500, message = "상세 내용은 500자 이하로 입력해 주세요.") String detail) {
}

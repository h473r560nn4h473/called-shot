package com.calledshot.report.dto;

import java.time.LocalDateTime;

import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.moderation.ModeratedContent;

/** 관리자 신고 대기 목록의 한 줄(대상 하나에 모인 처리 전 신고). preview 는 대상이 없어졌으면 null. */
public record ReportGroupResponse(
		ModerationTargetType targetType,
		Long targetId,
		long reportCount,
		LocalDateTime lastReportedAt,
		String preview,
		boolean targetHidden,
		boolean targetDeleted) {

	public static ReportGroupResponse of(ModerationTargetType targetType, Long targetId, long reportCount,
			LocalDateTime lastReportedAt, ModeratedContent content) {
		return content == null
				? new ReportGroupResponse(targetType, targetId, reportCount, lastReportedAt, null, false, true)
				: new ReportGroupResponse(targetType, targetId, reportCount, lastReportedAt, content.preview(),
						content.hidden(), content.deleted());
	}

}

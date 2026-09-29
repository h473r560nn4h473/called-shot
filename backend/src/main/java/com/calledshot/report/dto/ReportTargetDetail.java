package com.calledshot.report.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.report.Report;
import com.calledshot.report.ReportReason;
import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.moderation.ModeratedContent;
import com.calledshot.user.dto.AuthorResponse;

/** 관리자가 처리하기 전에 보는 대상과 그 대상에 들어온 처리 전 신고들(오래된 순). */
public record ReportTargetDetail(
		ModerationTargetType targetType,
		Long targetId,
		Long ownerId,
		String preview,
		boolean hidden,
		boolean deleted,
		List<Item> reports) {

	public record Item(Long id, AuthorResponse reporter, ReportReason reason, String detail,
			LocalDateTime createdAt) {

		static Item from(Report report) {
			return new Item(report.getId(), AuthorResponse.from(report.getReporter()), report.getReason(),
					report.getDetail(), report.getCreatedAt());
		}

	}

	public static ReportTargetDetail of(ModerationTargetType targetType, ModeratedContent content, List<Report> reports) {
		return new ReportTargetDetail(targetType, content.id(), content.ownerId(), content.preview(), content.hidden(),
				content.deleted(), reports.stream().map(Item::from).toList());
	}

}

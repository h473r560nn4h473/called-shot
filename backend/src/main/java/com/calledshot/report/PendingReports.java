package com.calledshot.report;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;

/**
 * 대상에 모인 처리 전 신고를 관리자 결정에 맞춰 닫는다(위반이면 RESOLVED 이고 위반이 아니면 REJECTED).
 * 신고 처리 화면뿐 아니라 콘텐츠 관리에서 숨기거나 풀거나 지울 때도 닫아야 남은 신고가 다음 신고 한 건과 합쳐져
 * 관리자가 푼 글을 다시 자동으로 숨기지 않는다. 대상 행을 잠근 같은 트랜잭션 안에서 부른다.
 */
@Component
@RequiredArgsConstructor
public class PendingReports {

	private final ReportRepository reportRepository;
	private final AdminActionLogger actionLogger;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	/** 처리 전 신고가 없으면 아무것도 하지 않는다. 신고한 회원들에게 결과를 알린다. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void close(Long adminId, ModerationTargetType targetType, Long targetId, ReportStatus status) {
		List<Long> reporterIds = reportRepository.findPendingReporterIds(targetType, targetId);
		if (reporterIds.isEmpty()) {
			return;
		}
		reportRepository.closePending(targetType, targetId, status, adminId, LocalDateTime.now(clock));
		actionLogger.log(adminId,
				status == ReportStatus.RESOLVED ? AdminAction.RESOLVE_REPORT : AdminAction.REJECT_REPORT,
				AdminTargetType.valueOf(targetType.name()), targetId, null);
		events.publishEvent(new NotificationRequested(
				status == ReportStatus.RESOLVED ? NotificationType.REPORT_RESOLVED : NotificationType.REPORT_REJECTED,
				reporterIds, NotificationTargetType.valueOf(targetType.name()), targetId, null));
	}

}

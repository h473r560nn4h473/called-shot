package com.calledshot.report;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.moderation.ModeratedContent;
import com.calledshot.moderation.ModerationTarget;
import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.report.ReportRepository.ReportGroup;
import com.calledshot.report.dto.ReportGroupResponse;
import com.calledshot.report.dto.ReportTargetDetail;

/**
 * 관리자 신고 처리. 대상 하나에 모인 처리 전 신고를 한꺼번에 처리한다.
 * 신고 접수와 같은 대상 행 잠금을 잡고 처리하므로 처리하는 사이에 들어온 신고는 이번 묶음에 섞이지 않고 다음 차례로 남는다.
 */
@Service
public class ReportAdminService {

	private final ReportRepository reportRepository;
	private final ReportProperties properties;
	private final ApplicationEventPublisher events;
	private final AdminActionLogger actionLogger;
	private final Clock clock;
	private final Map<ModerationTargetType, ModerationTarget> targets = new EnumMap<>(ModerationTargetType.class);

	public ReportAdminService(ReportRepository reportRepository, ReportProperties properties,
			ApplicationEventPublisher events, AdminActionLogger actionLogger, Clock clock, List<ModerationTarget> targets) {
		this.reportRepository = reportRepository;
		this.properties = properties;
		this.events = events;
		this.actionLogger = actionLogger;
		this.clock = clock;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Transactional(readOnly = true)
	public PageResponse<ReportGroupResponse> pending(Pageable pageable) {
		Page<ReportGroup> groups = reportRepository.findGroups(ReportStatus.PENDING, pageable);
		Map<ModerationTargetType, Map<Long, ModeratedContent>> contents = groups.getContent().stream()
				.collect(Collectors.groupingBy(ReportGroup::getTargetType,
						Collectors.mapping(ReportGroup::getTargetId, Collectors.toList())))
				.entrySet().stream()
				.collect(Collectors.toMap(Map.Entry::getKey,
						entry -> targets.get(entry.getKey()).findAll(entry.getValue())));
		return PageResponse.of(groups, group -> ReportGroupResponse.of(group.getTargetType(), group.getTargetId(),
				group.getReportCount(), group.getLastReportedAt(),
				contents.get(group.getTargetType()).get(group.getTargetId())));
	}

	@Transactional(readOnly = true)
	public ReportTargetDetail detail(ModerationTargetType targetType, Long targetId) {
		List<Report> reports = reportRepository.findByTargetTypeAndTargetIdAndStatusOrderByIdAsc(targetType, targetId,
				ReportStatus.PENDING);
		if (reports.isEmpty()) {
			throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
		}
		ModerationTarget target = targets.get(targetType);
		ModeratedContent content = target.findAll(List.of(targetId)).get(targetId);
		if (content == null) {
			throw new BusinessException(target.notFound());
		}
		return ReportTargetDetail.of(targetType, content, reports);
	}

	/** 위반으로 보고 숨긴다(이미 숨겼거나 작성자가 지웠으면 그대로 둔다). */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void resolve(Long adminId, ModerationTargetType targetType, Long targetId) {
		ModerationTarget target = targets.get(targetType);
		ModeratedContent content = lockWithPendingReports(target, targetId).content();
		if (!content.hidden() && !content.deleted()) {
			target.hide(targetId);
		}
		close(targetType, targetId, ReportStatus.RESOLVED, adminId);
	}

	/**
	 * 위반이 아니라고 보고 이 신고들 때문에 자동으로 숨겨진 것이면 다시 보이게 한다.
	 * 신고가 임계값에 못 미쳤는데 숨겨져 있으면 다른 이유(관리자가 직접 숨김 등)이므로 그대로 둔다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void reject(Long adminId, ModerationTargetType targetType, Long targetId) {
		ModerationTarget target = targets.get(targetType);
		Locked locked = lockWithPendingReports(target, targetId);
		if (locked.content().hidden() && locked.pending() >= properties.autoHideThreshold()) {
			target.unhide(targetId);
		}
		close(targetType, targetId, ReportStatus.REJECTED, adminId);
	}

	/** 처리 전 신고를 모두 처리 완료로 바꾸고 신고한 회원들에게 결과를 알린다. */
	private void close(ModerationTargetType targetType, Long targetId, ReportStatus status, Long adminId) {
		List<Long> reporterIds = reportRepository.findPendingReporterIds(targetType, targetId);
		reportRepository.closePending(targetType, targetId, status, adminId, LocalDateTime.now(clock));
		actionLogger.log(adminId,
				status == ReportStatus.RESOLVED ? AdminAction.RESOLVE_REPORT : AdminAction.REJECT_REPORT,
				AdminTargetType.valueOf(targetType.name()), targetId, null);
		events.publishEvent(new NotificationRequested(
				status == ReportStatus.RESOLVED ? NotificationType.REPORT_RESOLVED : NotificationType.REPORT_REJECTED,
				reporterIds, NotificationTargetType.valueOf(targetType.name()), targetId, null));
	}

	private Locked lockWithPendingReports(ModerationTarget target, Long targetId) {
		ModeratedContent content = target.lock(targetId)
				.orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
		long pending = reportRepository.countByTargetTypeAndTargetIdAndStatus(target.type(), targetId,
				ReportStatus.PENDING);
		if (pending == 0) {
			throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
		}
		return new Locked(content, pending);
	}

	private record Locked(ModeratedContent content, long pending) {
	}

}

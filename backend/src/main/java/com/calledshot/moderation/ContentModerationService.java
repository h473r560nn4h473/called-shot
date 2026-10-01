package com.calledshot.moderation;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.web.PageResponse;
import com.calledshot.report.PendingReports;
import com.calledshot.report.ReportStatus;

/**
 * 관리자의 콘텐츠 관리: 리뷰·게시글·댓글·메뉴를 숨기거나 풀거나 지운다(내용 수정은 하지 않는다).
 * 신고 처리와 같은 대상 행 잠금을 잡으므로 신고·댓글 쓰기와 겹쳐도 상태와 댓글 수가 어긋나지 않는다.
 * 이미 그 상태면(다시 숨김 등) 아무것도 하지 않고 이력도 남기지 않는다.
 * 대상에 처리 전 신고가 있으면 이 결정으로 함께 닫는다(숨김·삭제는 위반이고 해제는 위반 아님).
 */
@Service
public class ContentModerationService {

	private final AdminActionLogger actionLogger;
	private final PendingReports pendingReports;
	private final Map<ModerationTargetType, ModerationTarget> targets = new EnumMap<>(ModerationTargetType.class);

	public ContentModerationService(AdminActionLogger actionLogger, PendingReports pendingReports,
			List<ModerationTarget> targets) {
		this.actionLogger = actionLogger;
		this.pendingReports = pendingReports;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Transactional(readOnly = true)
	public PageResponse<ModeratedContent> list(ModerationTargetType type, ContentFilter filter, Pageable pageable) {
		return PageResponse.of(targets.get(type).list(filter, pageable), Function.identity());
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void hide(Long adminId, ModerationTargetType type, Long targetId) {
		ModerationTarget target = targets.get(type);
		if (!notDeleted(target, targetId).hidden()) {
			target.hide(targetId);
			log(adminId, AdminAction.HIDE, type, targetId);
		}
		pendingReports.close(adminId, type, targetId, ReportStatus.RESOLVED);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void unhide(Long adminId, ModerationTargetType type, Long targetId) {
		ModerationTarget target = targets.get(type);
		if (notDeleted(target, targetId).hidden()) {
			target.unhide(targetId);
			log(adminId, AdminAction.UNHIDE, type, targetId);
		}
		pendingReports.close(adminId, type, targetId, ReportStatus.REJECTED);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long adminId, ModerationTargetType type, Long targetId) {
		ModerationTarget target = targets.get(type);
		ModeratedContent content = target.lock(targetId)
				.orElseThrow(() -> new BusinessException(target.notFound()));
		if (!content.deleted()) {
			target.delete(targetId);
			log(adminId, AdminAction.DELETE, type, targetId);
		}
		pendingReports.close(adminId, type, targetId, ReportStatus.RESOLVED);
	}

	/** 지운 대상은 숨기거나 풀 수 없다(없는 것으로 본다). */
	private ModeratedContent notDeleted(ModerationTarget target, Long targetId) {
		return target.lock(targetId)
				.filter(content -> !content.deleted())
				.orElseThrow(() -> new BusinessException(target.notFound()));
	}

	private void log(Long adminId, AdminAction action, ModerationTargetType type, Long targetId) {
		actionLogger.log(adminId, action, AdminTargetType.valueOf(type.name()), targetId, null);
	}

}

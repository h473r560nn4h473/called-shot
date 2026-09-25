package com.calledshot.report;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.report.dto.ReportRequest;
import com.calledshot.report.dto.ReportResponse;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 신고 접수. 대상 행을 잠그고 처리하므로 같은 대상에 신고가 동시에 몰려도 차례로 세어지고
 * 처리 전 신고가 임계값에 닿는 순간 한 번만 숨긴다. 잠근 뒤 최신 값을 읽도록 READ COMMITTED 로 둔다.
 */
@Service
public class ReportService {

	private final ReportRepository reportRepository;
	private final UserRepository userRepository;
	private final ReportProperties properties;
	private final Map<ReportTargetType, ReportTarget> targets = new EnumMap<>(ReportTargetType.class);

	public ReportService(ReportRepository reportRepository, UserRepository userRepository,
			ReportProperties properties, List<ReportTarget> targets) {
		this.reportRepository = reportRepository;
		this.userRepository = userRepository;
		this.properties = properties;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReportResponse report(Long userId, ReportRequest request) {
		User reporter = userRepository.findById(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		String detail = request.detail() == null || request.detail().isBlank() ? null : request.detail().strip();
		if (request.reason() == ReportReason.OTHER && detail == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "기타 사유는 상세 내용을 적어 주세요.");
		}
		ReportTargetType type = request.targetType();
		Long targetId = request.targetId();
		ReportTarget target = targets.get(type);
		ReportedContent content = target.lock(targetId)
				.filter(ReportedContent::open)
				.orElseThrow(() -> new BusinessException(target.notFound()));
		if (content.isOwnedBy(userId)) {
			throw new BusinessException(ErrorCode.CANNOT_REPORT_OWN);
		}
		if (reportRepository.existsByTargetTypeAndTargetIdAndReporterId(type, targetId, userId)) {
			throw new BusinessException(ErrorCode.ALREADY_REPORTED);
		}
		Report report = reportRepository.save(Report.file(type, targetId, reporter, request.reason(), detail));
		ReportResponse response = new ReportResponse(report.getId());
		if (reportRepository.countByTargetTypeAndTargetIdAndStatus(type, targetId, ReportStatus.PENDING)
				>= properties.autoHideThreshold()) {
			target.hide(targetId);
		}
		return response;
	}

}

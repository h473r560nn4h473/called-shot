package com.calledshot.report;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.report.dto.ReportGroupResponse;
import com.calledshot.report.dto.ReportTargetDetail;

/** 신고 처리. 대상은 종류(REVIEW·POST·COMMENT·MENU)와 id 로 가리킨다. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reports")
public class AdminReportController {

	private final ReportAdminService reportAdminService;

	@GetMapping
	public PageResponse<ReportGroupResponse> pending(@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return reportAdminService.pending(PageRequest.of(page, size));
	}

	@GetMapping("/{targetType}/{targetId}")
	public ReportTargetDetail detail(@PathVariable ModerationTargetType targetType, @PathVariable Long targetId) {
		return reportAdminService.detail(targetType, targetId);
	}

	@PostMapping("/{targetType}/{targetId}/resolve")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void resolve(@AuthenticationPrincipal AuthUser authUser, @PathVariable ModerationTargetType targetType,
			@PathVariable Long targetId) {
		reportAdminService.resolve(authUser.id(), targetType, targetId);
	}

	@PostMapping("/{targetType}/{targetId}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void reject(@AuthenticationPrincipal AuthUser authUser, @PathVariable ModerationTargetType targetType,
			@PathVariable Long targetId) {
		reportAdminService.reject(authUser.id(), targetType, targetId);
	}

}

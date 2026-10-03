package com.calledshot.storereport;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.storereport.dto.AdminStoreReportResponse;
import com.calledshot.storereport.dto.StoreReportRejectRequest;
import com.calledshot.storereport.dto.StoreReportResponse;

/** 관리자 전용(/api/admin/** 은 보안 설정에서 ADMIN 만 통과). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/store-reports")
public class AdminStoreReportController {

	private final StoreReportReviewService reviewService;

	@GetMapping
	public PageResponse<AdminStoreReportResponse> queue(
			@RequestParam(defaultValue = "PENDING") ApprovalStatus status,
			@RequestParam(required = false) StoreReportType type,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return reviewService.queue(status, type, PageRequest.of(page, size));
	}

	/** 증거 사진에는 사람이나 차 번호가 찍힐 수 있어 브라우저·프록시에 남지 않게 한다(no-store). */
	@GetMapping("/{id}/evidence/{imageId}")
	public ResponseEntity<byte[]> evidence(@PathVariable Long id, @PathVariable Long imageId) {
		StoreReportReviewService.Evidence evidence = reviewService.evidence(id, imageId);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(evidence.contentType()))
				.cacheControl(CacheControl.noStore())
				.body(evidence.bytes());
	}

	@PostMapping("/{id}/approve")
	public StoreReportResponse approve(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		return reviewService.approve(authUser.id(), id);
	}

	@PostMapping("/{id}/reject")
	public StoreReportResponse reject(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody StoreReportRejectRequest request) {
		return reviewService.reject(authUser.id(), id, request.reason());
	}

}

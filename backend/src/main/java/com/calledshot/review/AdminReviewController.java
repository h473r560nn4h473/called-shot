package com.calledshot.review;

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
import com.calledshot.review.dto.AdminReviewResponse;
import com.calledshot.review.dto.ApproveRequest;
import com.calledshot.review.dto.RejectRequest;
import com.calledshot.review.dto.ReviewResponse;

/** 관리자 전용(/api/admin/** 은 보안 설정에서 ADMIN 만 통과). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reviews")
public class AdminReviewController {

	private final ReviewApprovalService approvalService;

	@GetMapping
	public PageResponse<AdminReviewResponse> queue(
			@RequestParam(defaultValue = "PENDING") ApprovalStatus status,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return approvalService.queue(status, PageRequest.of(page, size));
	}

	/** 영수증은 개인 정보가 찍힐 수 있어 브라우저·프록시에 남지 않게 한다(no-store). */
	@GetMapping("/{id}/receipt")
	public ResponseEntity<byte[]> receipt(@PathVariable Long id) {
		ReviewApprovalService.Receipt receipt = approvalService.receipt(id);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(receipt.contentType()))
				.cacheControl(CacheControl.noStore())
				.body(receipt.bytes());
	}

	@PostMapping("/{id}/approve")
	public ReviewResponse approve(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody ApproveRequest request) {
		return approvalService.approve(authUser.id(), id, request.updatedAt());
	}

	@PostMapping("/{id}/reject")
	public ReviewResponse reject(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody RejectRequest request) {
		return approvalService.reject(authUser.id(), id, request.reason(), request.updatedAt());
	}

}

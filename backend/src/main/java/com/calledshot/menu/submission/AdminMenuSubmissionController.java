package com.calledshot.menu.submission;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.menu.submission.dto.AdminMenuSubmissionResponse;
import com.calledshot.menu.submission.dto.MenuSubmissionResponse;
import com.calledshot.menu.submission.dto.MenuSubmissionReviewRequest;

/** 관리자 전용(/api/admin/** 은 보안 설정에서 ADMIN 만 통과). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/menu-submissions")
public class AdminMenuSubmissionController {

	private final MenuSubmissionReviewService reviewService;

	@GetMapping
	public PageResponse<AdminMenuSubmissionResponse> queue(
			@RequestParam(defaultValue = "PENDING") ApprovalStatus status,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return reviewService.queue(status, PageRequest.of(page, size));
	}

	@DeleteMapping("/{id}/photo")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void removePhoto(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		reviewService.removePhoto(authUser.id(), id);
	}

	@PostMapping("/{id}/review")
	public MenuSubmissionResponse review(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody MenuSubmissionReviewRequest request) {
		return reviewService.review(authUser.id(), id, request.approvedItemIds(), request.rejectReason());
	}

}

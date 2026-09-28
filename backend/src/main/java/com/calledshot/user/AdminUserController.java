package com.calledshot.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.user.dto.AdminUserResponse;
import com.calledshot.user.dto.SuspendRequest;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/users")
public class AdminUserController {

	private final AdminUserService adminUserService;

	/** q: 닉네임·이메일 일부. status: ACTIVE | SUSPENDED | WITHDRAWN */
	@GetMapping
	public PageResponse<AdminUserResponse> search(
			@RequestParam(required = false) @Size(max = 50, message = "검색어는 50자 이하로 입력해 주세요.") String q,
			@RequestParam(required = false) UserStatus status,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return adminUserService.search(q, status, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
	}

	@PostMapping("/{id}/suspend")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void suspend(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody SuspendRequest request) {
		adminUserService.suspend(authUser.id(), id, request.days(), request.reason());
	}

	@PostMapping("/{id}/unsuspend")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unsuspend(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		adminUserService.unsuspend(authUser.id(), id);
	}

}

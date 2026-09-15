package com.calledshot.menu.submission;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.menu.submission.dto.MenuSubmissionRequest;
import com.calledshot.menu.submission.dto.MenuSubmissionResponse;

@RestController
@RequiredArgsConstructor
public class MenuSubmissionController {

	private final MenuSubmissionService menuSubmissionService;

	/** 사진(file)과 메뉴 목록(JSON 인 request)을 한 요청에 담아 보낸다. */
	@PostMapping(path = "/api/restaurants/{restaurantId}/menu-submissions",
			consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public MenuSubmissionResponse submit(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long restaurantId,
			@RequestPart("file") MultipartFile file, @Valid @RequestPart("request") MenuSubmissionRequest request) {
		return menuSubmissionService.submit(authUser.id(), restaurantId, file, request.items());
	}

	@GetMapping("/api/users/me/menu-submissions")
	public PageResponse<MenuSubmissionResponse> mySubmissions(@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return menuSubmissionService.mySubmissions(authUser.id(), PageRequest.of(page, size));
	}

	@PutMapping("/api/menu-submissions/{id}")
	public MenuSubmissionResponse replaceItems(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody MenuSubmissionRequest request) {
		return menuSubmissionService.replaceItems(authUser.id(), id, request.items());
	}

	@DeleteMapping("/api/menu-submissions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void cancel(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		menuSubmissionService.cancel(authUser.id(), id);
	}

}

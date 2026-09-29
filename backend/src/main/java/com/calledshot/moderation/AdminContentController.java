package com.calledshot.moderation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;

/** 콘텐츠 관리. 대상은 종류(REVIEW·POST·COMMENT·MENU)와 id 로 가리킨다. 목록은 최신순. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/contents")
public class AdminContentController {

	private final ContentModerationService moderationService;

	@GetMapping("/{type}")
	public PageResponse<ModeratedContent> list(@PathVariable ModerationTargetType type,
			@RequestParam(defaultValue = "ALL") ContentFilter filter,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return moderationService.list(type, filter, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
	}

	@PostMapping("/{type}/{id}/hide")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void hide(@AuthenticationPrincipal AuthUser authUser, @PathVariable ModerationTargetType type,
			@PathVariable Long id) {
		moderationService.hide(authUser.id(), type, id);
	}

	@PostMapping("/{type}/{id}/unhide")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unhide(@AuthenticationPrincipal AuthUser authUser, @PathVariable ModerationTargetType type,
			@PathVariable Long id) {
		moderationService.unhide(authUser.id(), type, id);
	}

	@DeleteMapping("/{type}/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal AuthUser authUser, @PathVariable ModerationTargetType type,
			@PathVariable Long id) {
		moderationService.delete(authUser.id(), type, id);
	}

}

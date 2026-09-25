package com.calledshot.post;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.post.dto.PostSummary;

/** 내가 쓴 글(신고로 숨겨진 글도 hidden 표시와 함께 나온다). */
@RestController
@RequiredArgsConstructor
public class MyPostController {

	private final PostService postService;

	@GetMapping("/api/users/me/posts")
	public PageResponse<PostSummary> myPosts(@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return postService.myPosts(authUser.id(), PageRequest.of(page, size));
	}

}

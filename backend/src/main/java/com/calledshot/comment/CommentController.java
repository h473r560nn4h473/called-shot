package com.calledshot.comment;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.comment.dto.CommentRequest;
import com.calledshot.comment.dto.CommentResponse;
import com.calledshot.comment.dto.MyCommentResponse;
import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;

/** 리뷰·게시글 댓글. 목록은 로그인 없이 볼 수 있다(루트 댓글 20개씩이고 답글은 전부 포함). */
@RestController
@RequiredArgsConstructor
public class CommentController {

	private final CommentService commentService;

	@GetMapping("/api/users/me/comments")
	public PageResponse<MyCommentResponse> myComments(@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "5") @Min(1) @Max(50) int size) {
		return commentService.myComments(authUser.id(), PageRequest.of(page, size));
	}

	@GetMapping("/api/reviews/{id}/comments")
	public PageResponse<CommentResponse> reviewComments(@PathVariable Long id,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return commentService.list(CommentTargetType.REVIEW, id, PageRequest.of(page, size));
	}

	@PostMapping("/api/reviews/{id}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentResponse writeOnReview(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody CommentRequest request) {
		return commentService.write(CommentTargetType.REVIEW, id, authUser.id(), request.content(), request.parentId());
	}

	@GetMapping("/api/posts/{id}/comments")
	public PageResponse<CommentResponse> postComments(@PathVariable Long id,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return commentService.list(CommentTargetType.POST, id, PageRequest.of(page, size));
	}

	@PostMapping("/api/posts/{id}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentResponse writeOnPost(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody CommentRequest request) {
		return commentService.write(CommentTargetType.POST, id, authUser.id(), request.content(), request.parentId());
	}

	@PutMapping("/api/comments/{id}")
	public CommentResponse edit(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody CommentRequest request) {
		return commentService.edit(authUser.id(), id, request.content());
	}

	@DeleteMapping("/api/comments/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		commentService.delete(authUser.id(), id);
	}

}

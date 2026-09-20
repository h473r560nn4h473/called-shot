package com.calledshot.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** parentId 는 답할 댓글(루트든 답글이든). 없으면 루트 댓글. 수정할 때는 무시한다. */
public record CommentRequest(
		@NotBlank(message = "댓글 내용을 입력해 주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해 주세요.")
		String content,

		Long parentId) {
}

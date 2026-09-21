package com.calledshot.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.calledshot.post.PostType;

/**
 * 글 작성·수정. type 은 작성할 때만 쓰고(없으면 GENERAL) 수정할 때는 무시한다.
 * contentHtml 은 에디터가 만든 HTML 이며 저장 전에 걸러 낸다. pinned 는 공지에만 쓸 수 있다.
 */
public record PostRequest(
		PostType type,

		@NotBlank(message = "제목을 입력해 주세요.")
		@Size(max = 100, message = "제목은 100자 이하로 입력해 주세요.")
		String title,

		@NotBlank(message = "내용을 입력해 주세요.")
		@Size(max = 50_000, message = "본문이 너무 깁니다.")
		String contentHtml,

		Boolean pinned) {

	public PostRequest {
		type = type == null ? PostType.GENERAL : type;
		title = title == null ? null : title.strip();
		pinned = pinned != null && pinned;
	}

}

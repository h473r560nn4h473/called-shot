package com.calledshot.post.dto;

import java.time.LocalDateTime;

import com.calledshot.post.Post;
import com.calledshot.post.PostType;
import com.calledshot.user.dto.AuthorResponse;

/** 목록의 한 줄(본문은 싣지 않는다). hidden 은 신고로 숨겨진 글(내 글 목록에만 나온다). */
public record PostSummary(
		Long id,
		PostType type,
		boolean pinned,
		String title,
		AuthorResponse author,
		int viewCount,
		int upCount,
		int downCount,
		int commentCount,
		boolean hidden,
		LocalDateTime createdAt) {

	public static PostSummary from(Post post) {
		return new PostSummary(post.getId(), post.getType(), post.isPinned(), post.getTitle(),
				AuthorResponse.from(post.getAuthor()), post.getViewCount(), post.getUpCount(), post.getDownCount(),
				post.getCommentCount(), post.isHidden(), post.getCreatedAt());
	}

}

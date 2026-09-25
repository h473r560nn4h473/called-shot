package com.calledshot.post.dto;

import java.time.LocalDateTime;

import com.calledshot.post.Post;
import com.calledshot.post.PostType;
import com.calledshot.user.dto.AuthorResponse;
import com.calledshot.vote.VoteType;

/**
 * 글 상세. contentHtml 은 저장할 때 걸러 낸 HTML 이다. myVote 는 보는 사람이 누른 표(없으면 null).
 * hidden 은 신고로 숨겨진 글(작성자 본인만 볼 수 있다).
 */
public record PostDetail(
		Long id,
		PostType type,
		boolean pinned,
		String title,
		String contentHtml,
		AuthorResponse author,
		int viewCount,
		int upCount,
		int downCount,
		VoteType myVote,
		int commentCount,
		boolean hidden,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {

	public PostDetail withViewCount(int viewCount) {
		return new PostDetail(id, type, pinned, title, contentHtml, author, viewCount, upCount, downCount, myVote,
				commentCount, hidden, createdAt, updatedAt);
	}

	public static PostDetail of(Post post, VoteType myVote) {
		return new PostDetail(post.getId(), post.getType(), post.isPinned(), post.getTitle(), post.getContentHtml(),
				AuthorResponse.from(post.getAuthor()), post.getViewCount(), post.getUpCount(), post.getDownCount(),
				myVote, post.getCommentCount(), post.isHidden(), post.getCreatedAt(), post.getUpdatedAt());
	}

}

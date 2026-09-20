package com.calledshot.comment.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.comment.Comment;
import com.calledshot.user.dto.AuthorResponse;

/**
 * 댓글 하나. 지운 루트 댓글은 답글 자리를 지키려고 deleted = true 로만 남기고 작성자·내용은 비운다.
 * mentionNickname 은 답글의 답글일 때 대상 작성자의 지금 닉네임. replies 는 루트 댓글에만 있다.
 */
public record CommentResponse(
		Long id,
		AuthorResponse author,
		String mentionNickname,
		String content,
		boolean deleted,
		LocalDateTime createdAt,
		LocalDateTime updatedAt,
		List<CommentResponse> replies) {

	public static CommentResponse of(Comment comment, List<CommentResponse> replies) {
		if (!comment.isVisible()) {
			return new CommentResponse(comment.getId(), null, null, null, true, comment.getCreatedAt(), null, replies);
		}
		String mention = comment.getMentionUser() == null ? null : AuthorResponse.nicknameOf(comment.getMentionUser());
		return new CommentResponse(comment.getId(), AuthorResponse.from(comment.getAuthor()), mention,
				comment.getContent(), false, comment.getCreatedAt(), comment.getUpdatedAt(), replies);
	}

	public static CommentResponse of(Comment comment) {
		return of(comment, null);
	}

}

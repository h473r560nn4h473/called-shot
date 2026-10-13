package com.calledshot.post;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.comment.CommentTarget;
import com.calledshot.comment.CommentTargetType;
import com.calledshot.comment.CommentedContent;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/** 게시글의 댓글. 공개된 글에만 보고 쓸 수 있다. */
@Component
@RequiredArgsConstructor
public class PostCommentTarget implements CommentTarget {

	private final PostRepository postRepository;

	@Override
	public CommentTargetType type() {
		return CommentTargetType.POST;
	}

	@Override
	public void checkOpen(Long targetId) {
		postRepository.findById(targetId)
				.filter(Post::isPublic)
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	@Override
	public CommentedContent lock(Long targetId, boolean openOnly) {
		return postRepository.findByIdForUpdate(targetId)
				.filter(post -> !openOnly || post.isPublic())
				.map(post -> new CommentedContent(post.getAuthor().getId(), post.isPublic(), post.getType() == PostType.NOTICE))
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	@Override
	public void addComments(Long targetId, int delta) {
		postRepository.addComments(targetId, delta);
	}

}

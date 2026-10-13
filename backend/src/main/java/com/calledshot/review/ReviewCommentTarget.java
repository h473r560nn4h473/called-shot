package com.calledshot.review;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.comment.CommentTarget;
import com.calledshot.comment.CommentTargetType;
import com.calledshot.comment.CommentedContent;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/** 리뷰의 댓글. 공개된 리뷰에만 보고 쓸 수 있다. */
@Component
@RequiredArgsConstructor
public class ReviewCommentTarget implements CommentTarget {

	private final ReviewRepository reviewRepository;

	@Override
	public CommentTargetType type() {
		return CommentTargetType.REVIEW;
	}

	@Override
	public void checkOpen(Long targetId) {
		reviewRepository.findById(targetId)
				.filter(Review::isPublic)
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
	}

	@Override
	public CommentedContent lock(Long targetId, boolean openOnly) {
		return reviewRepository.findByIdForUpdate(targetId)
				.filter(review -> !openOnly || review.isPublic())
				.map(review -> new CommentedContent(review.getAuthor().getId(), review.isPublic(), false))
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
	}

	@Override
	public void addComments(Long targetId, int delta) {
		reviewRepository.addComments(targetId, delta);
	}

}

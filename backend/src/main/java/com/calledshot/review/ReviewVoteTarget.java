package com.calledshot.review;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.vote.Votable;
import com.calledshot.vote.VoteTarget;
import com.calledshot.vote.VoteTargetType;

/** 리뷰에 대한 추천. 공개된 리뷰에만 할 수 있다. */
@Component
@RequiredArgsConstructor
public class ReviewVoteTarget implements VoteTarget {

	private final ReviewRepository reviewRepository;

	@Override
	public VoteTargetType type() {
		return VoteTargetType.REVIEW;
	}

	@Override
	public Votable lockForVote(Long targetId) {
		return reviewRepository.findByIdForUpdate(targetId)
				.filter(Review::isPublic)
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
	}

	@Override
	public void addVotes(Long targetId, int upDelta, int downDelta) {
		reviewRepository.addVotes(targetId, upDelta, downDelta);
	}

}

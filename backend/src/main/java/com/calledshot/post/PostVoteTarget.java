package com.calledshot.post;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.vote.Votable;
import com.calledshot.vote.VoteTarget;
import com.calledshot.vote.VoteTargetType;

/** 게시글에 대한 추천. 공개된 글(숨김·삭제 아님)에만 할 수 있다. */
@Component
@RequiredArgsConstructor
public class PostVoteTarget implements VoteTarget {

	private final PostRepository postRepository;

	@Override
	public VoteTargetType type() {
		return VoteTargetType.POST;
	}

	@Override
	public Votable lockForVote(Long targetId) {
		return postRepository.findByIdForUpdate(targetId)
				.filter(Post::isPublic)
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	@Override
	public void addVotes(Long targetId, int upDelta, int downDelta) {
		postRepository.addVotes(targetId, upDelta, downDelta);
	}

}

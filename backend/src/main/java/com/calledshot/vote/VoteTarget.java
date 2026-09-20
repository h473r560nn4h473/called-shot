package com.calledshot.vote;

/**
 * 대상 종류마다 하나씩 둔다(예: 리뷰는 review 패키지). 투표 처리는 VoteService 가 공통으로 한다.
 */
public interface VoteTarget {

	VoteTargetType type();

	/**
	 * 대상 글을 잠그고 읽는다. 같은 글에 대한 표 처리가 한 번에 하나씩 일어나 추천 수가 어긋나지 않는다.
	 * 공개되지 않은 글(대기·숨김·삭제)이면 404.
	 */
	Votable lockForVote(Long targetId);

}

package com.calledshot.vote;

/** 추천을 받을 수 있는 글(리뷰·게시글). 추천·비추천 수는 글 행에 함께 둔다(목록 정렬·표시용). */
public interface Votable {

	Long authorId();

	int getUpCount();

	int getDownCount();

	void changeVoteCounts(int upDelta, int downDelta);

}

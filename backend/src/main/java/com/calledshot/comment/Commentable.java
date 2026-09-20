package com.calledshot.comment;

/** 댓글이 달리는 글(리뷰·게시글). 댓글 수는 목록에 보여 주려고 글 행에 함께 둔다. */
public interface Commentable {

	void changeCommentCount(int delta);

}

package com.calledshot.comment;

/** 대상 종류마다 하나씩 둔다(예: 리뷰는 review 패키지). 댓글 처리는 CommentService 가 공통으로 한다. */
public interface CommentTarget {

	CommentTargetType type();

	/** 댓글을 보거나 쓸 수 있는 글인지(공개된 글만). 아니면 404. */
	void checkOpen(Long targetId);

	/**
	 * 댓글 수를 바꾸기 전에 글 행을 잠근다. openOnly 면 공개된 글만(새 댓글)
	 * 아니면 상태와 상관없이(이미 숨겨진 글의 댓글을 지울 때도 수는 맞춘다).
	 */
	CommentedContent lock(Long targetId, boolean openOnly);

	/** 댓글 수만 바꾼다(글의 수정 시각은 그대로). lock 으로 잠근 뒤에 부른다. */
	void addComments(Long targetId, int delta);

}

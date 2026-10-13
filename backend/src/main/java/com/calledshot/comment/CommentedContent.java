package com.calledshot.comment;

/** 댓글이 달린 글(리뷰·게시글)의 작성자·지금 누구나 볼 수 있는 상태인지·공지인지(관리자는 공지에만 답신한다). */
public record CommentedContent(Long ownerId, boolean open, boolean notice) {
}

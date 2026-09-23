package com.calledshot.comment.dto;

import java.time.LocalDateTime;

import com.calledshot.comment.CommentTargetType;

/** 내 댓글과 원문 위치. 원문을 볼 수 없으면 제목·가게 이름과 가게 id는 비운다. */
public record MyCommentResponse(Long id, String content, boolean hidden, LocalDateTime createdAt,
		CommentTargetType targetType, Long targetId, String targetLabel, Long restaurantId) {

}

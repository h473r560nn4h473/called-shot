package com.calledshot.vote.dto;

import com.calledshot.vote.VoteType;

/** 표 처리 뒤의 추천·비추천 수와 내 표(취소했으면 null). */
public record VoteResult(int upCount, int downCount, VoteType myVote) {
}

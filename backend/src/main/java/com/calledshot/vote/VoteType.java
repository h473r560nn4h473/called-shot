package com.calledshot.vote;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 추천(UP 은 +1)·비추천(DOWN 은 -1). DB에는 값(value)으로 저장한다. */
@Getter
@RequiredArgsConstructor
public enum VoteType {

	UP(1),
	DOWN(-1);

	private final int value;

	public static VoteType of(int value) {
		return value > 0 ? UP : DOWN;
	}

}

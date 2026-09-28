package com.calledshot.global.util;

/**
 * 부분 일치 검색(LIKE '%검색어%')에 쓸 패턴. 검색어 속 % 와 _ 는 "아무 글자"가 아니라
 * 그 글자 자체로 찾도록 ESCAPE 문자를 붙인다. 쿼리에는 같은 ESCAPE 문자를 함께 넘긴다.
 */
public final class LikePatterns {

	public static final char ESCAPE = '\\';

	private LikePatterns() {
	}

	public static String containing(String keyword) {
		StringBuilder escaped = new StringBuilder("%");
		for (char c : keyword.toCharArray()) {
			if (c == ESCAPE || c == '%' || c == '_') {
				escaped.append(ESCAPE);
			}
			escaped.append(c);
		}
		return escaped.append('%').toString();
	}

}

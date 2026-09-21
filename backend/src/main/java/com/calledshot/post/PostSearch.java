package com.calledshot.post;

import org.springframework.data.jpa.domain.Specification;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/**
 * 게시글 목록의 검색 조건. 부분 일치(LIKE '%검색어%')로 찾는다.
 * 검색어 속 % 와 _ 는 "아무 글자"가 아니라 그 글자 자체로 찾도록 이스케이프한다.
 */
final class PostSearch {

	private static final char ESCAPE = '\\';

	/** 검색 대상. title: 제목. title_content: 제목+본문 글자. author: 작성자 닉네임 */
	enum Field {
		TITLE,
		TITLE_CONTENT,
		AUTHOR;

		static Field from(String value) {
			return switch (value) {
				case "title" -> TITLE;
				case "title_content" -> TITLE_CONTENT;
				case "author" -> AUTHOR;
				default -> throw new BusinessException(ErrorCode.INVALID_INPUT,
						"검색 대상은 title, title_content, author 중 하나입니다.");
			};
		}
	}

	private PostSearch() {
	}

	/** 누구나 볼 수 있는 글(숨김·삭제 아님) */
	static Specification<Post> visible() {
		return (root, query, cb) -> cb.and(cb.isFalse(root.get("hidden")), cb.isNull(root.get("deletedAt")));
	}

	static Specification<Post> notPinned() {
		return (root, query, cb) -> cb.isFalse(root.get("pinned"));
	}

	static Specification<Post> matches(String keyword, Field field) {
		String pattern = "%" + escape(keyword) + "%";
		return (root, query, cb) -> switch (field) {
			case TITLE -> cb.like(root.get("title"), pattern, ESCAPE);
			case TITLE_CONTENT -> cb.or(cb.like(root.get("title"), pattern, ESCAPE),
					cb.like(root.get("contentText"), pattern, ESCAPE));
			case AUTHOR -> cb.like(root.get("author").get("nickname"), pattern, ESCAPE);
		};
	}

	static String escape(String keyword) {
		StringBuilder escaped = new StringBuilder();
		for (char c : keyword.toCharArray()) {
			if (c == ESCAPE || c == '%' || c == '_') {
				escaped.append(ESCAPE);
			}
			escaped.append(c);
		}
		return escaped.toString();
	}

}

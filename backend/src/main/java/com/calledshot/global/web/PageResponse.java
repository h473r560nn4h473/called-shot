package com.calledshot.global.web;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/** 페이지 응답. 스프링의 Page 를 그대로 내보내면 내부 구조가 응답 형식이 되므로 필요한 값만 옮긴다. page 는 0부터. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

	public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
		return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}

}

package com.calledshot.post.dto;

import java.util.List;

import com.calledshot.global.web.PageResponse;

/** pinned: 상단 고정 공지(첫 페이지이고 검색하지 않을 때만). posts: 나머지 글 최신순. */
public record PostListResponse(List<PostSummary> pinned, PageResponse<PostSummary> posts) {
}

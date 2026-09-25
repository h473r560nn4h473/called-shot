package com.calledshot.post;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.report.ReportTarget;
import com.calledshot.report.ReportTargetType;
import com.calledshot.report.ReportedContent;

/** 게시글 신고. 공개된 글(숨김·삭제 아님)만 신고할 수 있다. 관리자 화면에는 제목을 보여 준다. */
@Component
@RequiredArgsConstructor
public class PostReportTarget implements ReportTarget {

	private final PostRepository postRepository;

	@Override
	public ReportTargetType type() {
		return ReportTargetType.POST;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.POST_NOT_FOUND;
	}

	@Override
	public Optional<ReportedContent> lock(Long targetId) {
		return postRepository.findByIdForUpdate(targetId).map(PostReportTarget::toContent);
	}

	@Override
	public void hide(Long targetId) {
		postRepository.setHidden(targetId, true);
	}

	@Override
	public void unhide(Long targetId) {
		postRepository.setHidden(targetId, false);
	}

	@Override
	public Map<Long, ReportedContent> findAll(Collection<Long> targetIds) {
		return postRepository.findAllById(targetIds).stream()
				.map(PostReportTarget::toContent)
				.collect(Collectors.toMap(ReportedContent::id, Function.identity()));
	}

	private static ReportedContent toContent(Post post) {
		return new ReportedContent(post.getId(), post.getAuthor().getId(), post.getTitle(), post.isPublic(),
				post.isHidden(), post.getDeletedAt() != null);
	}

}

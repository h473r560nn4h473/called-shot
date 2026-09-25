package com.calledshot.review;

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

/** 리뷰 신고. 공개된 리뷰(승인됐고 숨김·삭제 아님)만 신고할 수 있다. */
@Component
@RequiredArgsConstructor
public class ReviewReportTarget implements ReportTarget {

	private final ReviewRepository reviewRepository;

	@Override
	public ReportTargetType type() {
		return ReportTargetType.REVIEW;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.REVIEW_NOT_FOUND;
	}

	@Override
	public Optional<ReportedContent> lock(Long targetId) {
		return reviewRepository.findByIdForUpdate(targetId).map(ReviewReportTarget::toContent);
	}

	@Override
	public void hide(Long targetId) {
		reviewRepository.setHidden(targetId, true);
	}

	@Override
	public void unhide(Long targetId) {
		reviewRepository.setHidden(targetId, false);
	}

	@Override
	public Map<Long, ReportedContent> findAll(Collection<Long> targetIds) {
		return reviewRepository.findAllById(targetIds).stream()
				.map(ReviewReportTarget::toContent)
				.collect(Collectors.toMap(ReportedContent::id, Function.identity()));
	}

	private static ReportedContent toContent(Review review) {
		return new ReportedContent(review.getId(), review.getAuthor().getId(),
				ReportedContent.shorten(review.getContent()), review.isPublic(), review.isHidden(), review.isDeleted());
	}

}

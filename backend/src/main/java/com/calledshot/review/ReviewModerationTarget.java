package com.calledshot.review;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.moderation.ContentFilter;
import com.calledshot.moderation.ModeratedContent;
import com.calledshot.moderation.ModerationTarget;
import com.calledshot.moderation.ModerationTargetType;

/** 리뷰 신고·관리. 공개된 리뷰(승인됐고 숨김·삭제 아님)만 신고할 수 있다. */
@Component
@RequiredArgsConstructor
public class ReviewModerationTarget implements ModerationTarget {

	private final ReviewRepository reviewRepository;
	private final ReviewService reviewService;

	@Override
	public ModerationTargetType type() {
		return ModerationTargetType.REVIEW;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.REVIEW_NOT_FOUND;
	}

	@Override
	public Optional<ModeratedContent> lock(Long targetId) {
		return reviewRepository.findByIdForUpdate(targetId).map(ReviewModerationTarget::toContent);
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
	public void delete(Long targetId) {
		reviewService.discardByAdmin(targetId);
	}

	@Override
	public Map<Long, ModeratedContent> findAll(Collection<Long> targetIds) {
		return reviewRepository.findAllById(targetIds).stream()
				.map(ReviewModerationTarget::toContent)
				.collect(Collectors.toMap(ModeratedContent::id, Function.identity()));
	}

	@Override
	public Page<ModeratedContent> list(ContentFilter filter, Pageable pageable) {
		Page<Review> page = switch (filter) {
			case ALL -> reviewRepository.findAll(pageable);
			case HIDDEN -> reviewRepository.findByHiddenTrueAndDeletedAtIsNull(pageable);
			case DELETED -> reviewRepository.findByDeletedAtIsNotNull(pageable);
		};
		return page.map(ReviewModerationTarget::toContent);
	}

	private static ModeratedContent toContent(Review review) {
		return new ModeratedContent(review.getId(), review.getAuthor().getId(),
				ModeratedContent.shorten(review.getContent()), review.isPublic(), review.isPublic(), review.isHidden(),
				review.isDeleted(), review.getCreatedAt());
	}

}

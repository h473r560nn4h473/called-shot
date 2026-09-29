package com.calledshot.comment;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.moderation.ContentFilter;
import com.calledshot.moderation.ModeratedContent;
import com.calledshot.moderation.ModerationTarget;
import com.calledshot.moderation.ModerationTargetType;

/**
 * 댓글 신고·관리. 보이는 댓글이면서 댓글이 달린 글도 공개 상태일 때만 신고할 수 있다.
 * 숨기거나 풀거나 지우면 글의 댓글 수도 함께 바꾸므로 댓글 삭제와 같은 순서(글 행 → 댓글 행)로 잠근다.
 */
@Component
public class CommentModerationTarget implements ModerationTarget {

	private final CommentRepository commentRepository;
	private final Clock clock;
	private final Map<CommentTargetType, CommentTarget> targets = new EnumMap<>(CommentTargetType.class);

	public CommentModerationTarget(CommentRepository commentRepository, Clock clock, List<CommentTarget> targets) {
		this.commentRepository = commentRepository;
		this.clock = clock;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Override
	public ModerationTargetType type() {
		return ModerationTargetType.COMMENT;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.COMMENT_NOT_FOUND;
	}

	@Override
	public Optional<ModeratedContent> lock(Long targetId) {
		return commentRepository.findPlace(targetId).flatMap(place -> {
			CommentedContent parent = targets.get(place.getTargetType()).lock(place.getTargetId(), false);
			return commentRepository.findByIdForUpdate(targetId)
					.map(comment -> toContent(comment, comment.isVisible() && parent.open()));
		});
	}

	@Override
	public void hide(Long targetId) {
		changeHidden(targetId, true);
	}

	@Override
	public void unhide(Long targetId) {
		changeHidden(targetId, false);
	}

	/** 지우지 않은 댓글만 댓글 수에 들어가 있으므로 그런 댓글을 숨기면 하나 빼고 풀면 하나 더한다. */
	private void changeHidden(Long commentId, boolean hidden) {
		Comment comment = commentRepository.findById(commentId).orElseThrow();
		if (comment.isHidden() == hidden) {
			return;
		}
		boolean counted = comment.getDeletedAt() == null;
		CommentTarget target = targets.get(comment.getTargetType());
		Long targetId = comment.getTargetId();
		commentRepository.setHidden(commentId, hidden);
		if (counted) {
			target.addComments(targetId, hidden ? -1 : 1);
		}
	}

	/** 숨긴 댓글도 지울 수 있다. 보이던 댓글이었을 때만 댓글 수에서 뺀다. */
	@Override
	public void delete(Long targetId) {
		Comment comment = commentRepository.findById(targetId).orElseThrow();
		boolean counted = comment.isVisible();
		CommentTarget target = targets.get(comment.getTargetType());
		Long parentId = comment.getTargetId();
		if (commentRepository.markDeletedByAdmin(targetId, LocalDateTime.now(clock)) == 1 && counted) {
			target.addComments(parentId, -1);
		}
	}

	@Override
	public Map<Long, ModeratedContent> findAll(Collection<Long> targetIds) {
		return commentRepository.findAllById(targetIds).stream()
				.map(comment -> toContent(comment, comment.isVisible()))
				.collect(Collectors.toMap(ModeratedContent::id, Function.identity()));
	}

	@Override
	public Page<ModeratedContent> list(ContentFilter filter, Pageable pageable) {
		Page<Comment> page = switch (filter) {
			case ALL -> commentRepository.findAll(pageable);
			case HIDDEN -> commentRepository.findByHiddenTrueAndDeletedAtIsNull(pageable);
			case DELETED -> commentRepository.findByDeletedAtIsNotNull(pageable);
		};
		return page.map(comment -> toContent(comment, comment.isVisible()));
	}

	private static ModeratedContent toContent(Comment comment, boolean open) {
		return new ModeratedContent(comment.getId(), comment.getAuthor().getId(),
				ModeratedContent.shorten(comment.getContent()), open, open, comment.isHidden(),
				comment.getDeletedAt() != null, comment.getCreatedAt());
	}

}

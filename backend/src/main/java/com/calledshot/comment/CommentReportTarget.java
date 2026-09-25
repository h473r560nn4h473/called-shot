package com.calledshot.comment;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.report.ReportTarget;
import com.calledshot.report.ReportTargetType;
import com.calledshot.report.ReportedContent;

/**
 * 댓글 신고. 보이는 댓글이면서 댓글이 달린 글도 공개 상태일 때만 신고할 수 있다.
 * 숨기거나 풀면 글의 댓글 수도 함께 바꾸므로 댓글 삭제와 같은 순서(글 행 → 댓글 행)로 잠근다.
 */
@Component
public class CommentReportTarget implements ReportTarget {

	private final CommentRepository commentRepository;
	private final Map<CommentTargetType, CommentTarget> targets = new EnumMap<>(CommentTargetType.class);

	public CommentReportTarget(CommentRepository commentRepository, List<CommentTarget> targets) {
		this.commentRepository = commentRepository;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Override
	public ReportTargetType type() {
		return ReportTargetType.COMMENT;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.COMMENT_NOT_FOUND;
	}

	@Override
	public Optional<ReportedContent> lock(Long targetId) {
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

	@Override
	public Map<Long, ReportedContent> findAll(Collection<Long> targetIds) {
		return commentRepository.findAllById(targetIds).stream()
				.map(comment -> toContent(comment, comment.isVisible()))
				.collect(Collectors.toMap(ReportedContent::id, Function.identity()));
	}

	private static ReportedContent toContent(Comment comment, boolean open) {
		return new ReportedContent(comment.getId(), comment.getAuthor().getId(),
				ReportedContent.shorten(comment.getContent()), open, comment.isHidden(),
				comment.getDeletedAt() != null);
	}

}

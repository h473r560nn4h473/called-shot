package com.calledshot.comment;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.comment.dto.CommentResponse;
import com.calledshot.comment.dto.MyCommentResponse;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 댓글. 루트 댓글 단위로 페이지를 나누고 각 루트의 답글은 전부 함께 준다.
 * 수정·삭제는 작성자만 한다. 댓글 수는 글 행을 잠그고 바꿔(READ COMMITTED) 동시에 써도 어긋나지 않게 한다.
 */
@Service
public class CommentService {

	private final CommentRepository commentRepository;
	private final UserRepository userRepository;
	private final Clock clock;
	private final Map<CommentTargetType, CommentTarget> targets = new EnumMap<>(CommentTargetType.class);

	public CommentService(CommentRepository commentRepository, UserRepository userRepository, Clock clock,
			List<CommentTarget> targets) {
		this.commentRepository = commentRepository;
		this.userRepository = userRepository;
		this.clock = clock;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Transactional(readOnly = true)
	public PageResponse<MyCommentResponse> myComments(Long userId, Pageable pageable) {
		return PageResponse.of(commentRepository.findMine(userId, pageable), comment -> comment);
	}

	@Transactional(readOnly = true)
	public PageResponse<CommentResponse> list(CommentTargetType targetType, Long targetId, Pageable pageable) {
		targets.get(targetType).checkOpen(targetId);
		Page<Comment> roots = commentRepository.findRoots(targetType, targetId, pageable);
		Map<Long, List<CommentResponse>> replies = commentRepository
				.findByParentIdInAndDeletedAtIsNullAndHiddenFalseOrderByIdAsc(
						roots.getContent().stream().map(Comment::getId).toList()).stream()
				.collect(Collectors.groupingBy(Comment::getParentId,
						Collectors.mapping(CommentResponse::of, Collectors.toList())));
		return PageResponse.of(roots, root -> CommentResponse.of(root, replies.getOrDefault(root.getId(), List.of())));
	}

	/**
	 * parentId 가 루트면 그 아래 답글이 되고 답글이면 같은 루트 아래에 붙이며 그 답글의 작성자를 멘션한다.
	 * 다른 글의 댓글은 부모로 고를 수 없고(400) 지워진 댓글에는 답할 수 없다(404).
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public CommentResponse write(CommentTargetType targetType, Long targetId, Long userId, String content,
			Long parentId) {
		CommentTarget target = targets.get(targetType);
		target.lock(targetId, true);
		User author = userRepository.findById(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		Comment comment = parentId == null
				? Comment.root(targetType, targetId, author, content)
				: replyTo(targetType, targetId, parentId, author, content);
		commentRepository.save(comment);
		// 댓글 수를 바꾸는 쿼리가 영속성 컨텍스트를 비우므로 응답을 먼저 만든다.
		CommentResponse response = CommentResponse.of(comment);
		target.addComments(targetId, 1);
		return response;
	}

	@Transactional
	public CommentResponse edit(Long userId, Long commentId, String content) {
		Comment comment = ownComment(userId, commentId);
		comment.edit(content);
		return CommentResponse.of(comment);
	}

	/**
	 * 글 행을 잠근 뒤 "아직 안 지워졌을 때만 지우기"로 지운다. 같은 댓글을 두 번 지우는 요청이 겹쳐도
	 * 실제로 지운 쪽만 댓글 수를 줄인다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long userId, Long commentId) {
		Comment comment = ownComment(userId, commentId);
		CommentTarget target = targets.get(comment.getTargetType());
		target.lock(comment.getTargetId(), false);
		if (commentRepository.markDeleted(commentId, LocalDateTime.now(clock)) == 1) {
			target.addComments(comment.getTargetId(), -1);
		}
	}

	private Comment replyTo(CommentTargetType targetType, Long targetId, Long parentId, User author, String content) {
		Comment parent = commentRepository.findById(parentId)
				.filter(Comment::isVisible)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
		if (!parent.belongsTo(targetType, targetId)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "이 글의 댓글이 아닙니다.");
		}
		if (parent.isRoot()) {
			return Comment.reply(parent, null, author, content);
		}
		Comment root = commentRepository.findById(parent.getParentId())
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
		return Comment.reply(root, parent.getAuthor(), author, content);
	}

	private Comment ownComment(Long userId, Long commentId) {
		Comment comment = commentRepository.findById(commentId)
				.filter(Comment::isVisible)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
		if (!comment.isWrittenBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return comment;
	}

}

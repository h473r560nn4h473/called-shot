package com.calledshot.comment;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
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
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 댓글. 루트 댓글 단위로 페이지를 나누고 각 루트의 답글은 전부 함께 준다.
 * 수정·삭제는 작성자만 한다. 댓글 수는 글 행을 잠그고 바꿔(READ COMMITTED) 동시에 써도 어긋나지 않게 한다.
 */
@Service
public class CommentService {

	/** 루트 댓글 하나에 달 수 있는 답글 수. 목록은 루트의 답글을 한 번에 다 내려주므로 끝없이 쌓이지 않게 한다. */
	static final int MAX_REPLIES = 200;

	private final CommentRepository commentRepository;
	private final UserRepository userRepository;
	private final ApplicationEventPublisher events;
	private final Clock clock;
	private final Map<CommentTargetType, CommentTarget> targets = new EnumMap<>(CommentTargetType.class);

	public CommentService(CommentRepository commentRepository, UserRepository userRepository,
			ApplicationEventPublisher events, Clock clock, List<CommentTarget> targets) {
		this.commentRepository = commentRepository;
		this.userRepository = userRepository;
		this.events = events;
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
		CommentedContent commented = target.lock(targetId, true);
		User author = userRepository.findById(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (author.getRole() == Role.ADMIN && !commented.notice()) {
			throw new BusinessException(ErrorCode.ADMIN_NOT_ALLOWED);
		}
		Comment comment = parentId == null
				? Comment.root(targetType, targetId, author, content)
				: replyTo(targetType, targetId, parentId, author, content);
		commentRepository.save(comment);
		// 댓글 수를 바꾸는 쿼리가 영속성 컨텍스트를 비우므로 응답을 먼저 만든다.
		CommentResponse response = CommentResponse.of(comment);
		notifyAbout(comment, commented.ownerId(), userId);
		target.addComments(targetId, 1);
		return response;
	}

	/**
	 * 답글이면 루트 댓글 작성자(REPLY)와 언급된 사람(MENTION)에게 알리고 리뷰·글 작성자(COMMENT)에게도 알린다.
	 * 한 사람에게는 앞의 이유 하나로만 보내고 쓴 사람 본인에게는 보내지 않는다.
	 */
	private void notifyAbout(Comment comment, Long contentOwnerId, Long writerId) {
		Set<Long> notified = new HashSet<>(Set.of(writerId));
		if (!comment.isRoot()) {
			Long rootAuthorId = commentRepository.findById(comment.getParentId())
					.map(root -> root.getAuthor().getId())
					.orElse(null);
			notify(notified, rootAuthorId, NotificationType.REPLY, comment, writerId);
			if (comment.getMentionUser() != null) {
				notify(notified, comment.getMentionUser().getId(), NotificationType.MENTION, comment, writerId);
			}
		}
		notify(notified, contentOwnerId, NotificationType.COMMENT, comment, writerId);
	}

	private void notify(Set<Long> notified, Long recipientId, NotificationType type, Comment comment, Long writerId) {
		if (recipientId != null && notified.add(recipientId)) {
			events.publishEvent(NotificationRequested.to(recipientId, type,
					NotificationTargetType.valueOf(comment.getTargetType().name()), comment.getTargetId(), writerId));
		}
	}

	/**
	 * 공개된 글의 보이는 내 댓글만 고칠 수 있다. 신고·관리자 숨김과 겹쳐도 숨김을 덮어쓰지 않도록
	 * 댓글 행을 잠그고 최신 상태(READ COMMITTED)로 다시 확인한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public CommentResponse edit(Long userId, Long commentId, String content) {
		Comment comment = commentRepository.findByIdForUpdate(commentId)
				.filter(Comment::isVisible)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
		if (!comment.isWrittenBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		targets.get(comment.getTargetType()).checkOpen(comment.getTargetId());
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
			throw new BusinessException(ErrorCode.INVALID_INPUT, "다른 곳의 답신에는 답신할 수 없습니다.");
		}
		// 루트가 지워지거나 숨겨졌으면 그 아래에는 더 답할 수 없다(루트에 바로 답할 때와 같은 규칙).
		Comment root = parent.isRoot() ? parent : commentRepository.findById(parent.getParentId())
				.filter(Comment::isVisible)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
		// 대상 행을 잠근 뒤라 같은 루트의 답글이 동시에 들어와도 한도를 넘지 않는다.
		if (commentRepository.countByParentIdAndDeletedAtIsNullAndHiddenFalse(root.getId()) >= MAX_REPLIES) {
			throw new BusinessException(ErrorCode.TOO_MANY_REPLIES);
		}
		return Comment.reply(root, parent.isRoot() ? null : parent.getAuthor(), author, content);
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

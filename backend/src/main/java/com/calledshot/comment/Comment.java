package com.calledshot.comment;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.user.User;

/**
 * 댓글. 루트 댓글(parentId = null)과 답글 두 단계만 둔다. 답글에 다시 답하면 그 답글도 루트에 붙고
 * 누구에게 한 답인지는 mentionUser 로 남긴다(화면에는 "@닉네임 내용").
 */
@Getter
@Entity
@Table(name = "comment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 10)
	private CommentTargetType targetType;

	@Column(name = "target_id", nullable = false)
	private Long targetId;

	@Column(name = "parent_id")
	private Long parentId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "mention_user_id")
	private User mentionUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User author;

	@Column(nullable = false, length = 1000)
	private String content;

	@Column(nullable = false)
	private boolean hidden;

	@Column(name = "deleted_at")
	private LocalDateTime deletedAt;

	public static Comment root(CommentTargetType targetType, Long targetId, User author, String content) {
		return write(targetType, targetId, null, null, author, content);
	}

	public static Comment reply(Comment root, User mentionUser, User author, String content) {
		return write(root.targetType, root.targetId, root.id, mentionUser, author, content);
	}

	private static Comment write(CommentTargetType targetType, Long targetId, Long parentId, User mentionUser,
			User author, String content) {
		Comment comment = new Comment();
		comment.targetType = targetType;
		comment.targetId = targetId;
		comment.parentId = parentId;
		comment.mentionUser = mentionUser;
		comment.author = author;
		comment.content = content;
		return comment;
	}

	public boolean isRoot() {
		return parentId == null;
	}

	/** 지우지도 숨기지도 않은 댓글 */
	public boolean isVisible() {
		return deletedAt == null && !hidden;
	}

	public boolean isWrittenBy(Long userId) {
		return author.getId().equals(userId);
	}

	public boolean belongsTo(CommentTargetType targetType, Long targetId) {
		return this.targetType == targetType && this.targetId.equals(targetId);
	}

	public void edit(String content) {
		this.content = content;
	}

	public void delete(LocalDateTime now) {
		this.deletedAt = now;
	}

}

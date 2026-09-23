package com.calledshot.comment;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.comment.dto.MyCommentResponse;

public interface CommentRepository extends JpaRepository<Comment, Long> {

	/** 내 댓글·답글을 최신순으로. 숨긴 내 댓글은 표시하고 볼 수 없는 원문의 정보는 내보내지 않는다. */
	@Query(value = """
			SELECT new com.calledshot.comment.dto.MyCommentResponse(
			    c.id, c.content, c.hidden, c.createdAt, c.targetType, c.targetId,
			    CASE WHEN p.hidden = false AND p.deletedAt IS NULL THEN p.title
			         WHEN r.hidden = false AND r.deletedAt IS NULL
			              AND r.status = com.calledshot.global.entity.ApprovalStatus.APPROVED
			              AND restaurant.hidden = false THEN restaurant.name ELSE null END,
			    CASE WHEN r.hidden = false AND r.deletedAt IS NULL
			              AND r.status = com.calledshot.global.entity.ApprovalStatus.APPROVED
			              AND restaurant.hidden = false THEN restaurant.id ELSE null END)
			FROM Comment c
			LEFT JOIN Post p ON c.targetType = com.calledshot.comment.CommentTargetType.POST AND p.id = c.targetId
			LEFT JOIN Review r ON c.targetType = com.calledshot.comment.CommentTargetType.REVIEW AND r.id = c.targetId
			LEFT JOIN r.restaurant restaurant
			WHERE c.author.id = :userId AND c.deletedAt IS NULL ORDER BY c.id DESC
			""", countQuery = "SELECT COUNT(c) FROM Comment c WHERE c.author.id = :userId AND c.deletedAt IS NULL")
	Page<MyCommentResponse> findMine(Long userId, Pageable pageable);

	/**
	 * 보여 줄 루트 댓글을 오래된 순으로. 지운 루트라도 남은 답글이 있으면 자리("삭제된 댓글입니다")를 지키도록 포함한다.
	 */
	@EntityGraph(attributePaths = {"author", "author.profileImage"})
	@Query(value = "SELECT c FROM Comment c WHERE c.targetType = :targetType AND c.targetId = :targetId"
			+ " AND c.parentId IS NULL AND ((c.deletedAt IS NULL AND c.hidden = false)"
			+ " OR EXISTS (SELECT 1 FROM Comment r WHERE r.parentId = c.id AND r.deletedAt IS NULL AND r.hidden = false))"
			+ " ORDER BY c.id",
			countQuery = "SELECT COUNT(c) FROM Comment c WHERE c.targetType = :targetType AND c.targetId = :targetId"
					+ " AND c.parentId IS NULL AND ((c.deletedAt IS NULL AND c.hidden = false)"
					+ " OR EXISTS (SELECT 1 FROM Comment r WHERE r.parentId = c.id AND r.deletedAt IS NULL"
					+ " AND r.hidden = false))")
	Page<Comment> findRoots(CommentTargetType targetType, Long targetId, Pageable pageable);

	/** 아직 지워지지 않았을 때만 지운다. 같은 댓글을 두 번 지우는 요청이 겹쳐도 한 번만 1을 돌려준다. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Comment c SET c.deletedAt = :now WHERE c.id = :id AND c.deletedAt IS NULL")
	int markDeleted(Long id, LocalDateTime now);

	/** 한 페이지 루트들의 답글을 한 번에 오래된 순으로. */
	@EntityGraph(attributePaths = {"author", "author.profileImage", "mentionUser"})
	List<Comment> findByParentIdInAndDeletedAtIsNullAndHiddenFalseOrderByIdAsc(Collection<Long> parentIds);

}

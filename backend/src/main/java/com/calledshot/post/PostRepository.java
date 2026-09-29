package com.calledshot.post;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostRepository extends JpaRepository<Post, Long>, JpaSpecificationExecutor<Post> {

	/** 목록·검색. 조건은 PostSearch 가 만든다. 작성자·프로필 사진은 함께 읽는다. */
	@Override
	@EntityGraph(attributePaths = {"author", "author.profileImage"})
	Page<Post> findAll(Specification<Post> spec, Pageable pageable);

	/** 상단에 고정한 공지(숨김·삭제 제외)를 최신순으로. */
	@EntityGraph(attributePaths = {"author", "author.profileImage"})
	@Query("SELECT p FROM Post p WHERE p.pinned = true AND p.hidden = false AND p.deletedAt IS NULL ORDER BY p.id DESC")
	List<Post> findPinned();

	@EntityGraph(attributePaths = {"author", "author.profileImage"})
	@Query("SELECT p FROM Post p WHERE p.id = :id")
	Optional<Post> findWithAuthor(Long id);

	/** 내 글은 숨겨진 것을 포함해 지우지 않은 것 모두. */
	@EntityGraph(attributePaths = {"author", "author.profileImage"})
	Page<Post> findByAuthorIdAndDeletedAtIsNullOrderByIdDesc(Long authorId, Pageable pageable);

	/** 조회수만 올린다(엔티티를 거치지 않아 글의 수정 시각은 그대로다). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Post p SET p.viewCount = p.viewCount + 1 WHERE p.id = :id")
	int increaseViewCount(Long id);

	/** 추천·비추천 수만 바꾼다. 글 행을 잠근 뒤에 부른다. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Post p SET p.upCount = p.upCount + :upDelta, p.downCount = p.downCount + :downDelta"
			+ " WHERE p.id = :id")
	int addVotes(Long id, int upDelta, int downDelta);

	/** 댓글 수만 바꾼다. 글 행을 잠근 뒤에 부른다. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Post p SET p.commentCount = p.commentCount + :delta WHERE p.id = :id")
	int addComments(Long id, int delta);

	/** 글 행을 잠그고 읽는다. 작성자 수정·삭제와 추천·댓글 수 변경이 서로의 값을 덮어쓰지 않게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM Post p WHERE p.id = :id")
	Optional<Post> findByIdForUpdate(Long id);

	/** 숨김 표시만 바꾼다(수정 시각은 그대로). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Post p SET p.hidden = :hidden WHERE p.id = :id")
	int setHidden(Long id, boolean hidden);

	/** 관리자 목록: 숨긴 것(지우지 않은 것만). */
	Page<Post> findByHiddenTrueAndDeletedAtIsNull(Pageable pageable);

	/** 관리자 목록: 지운 것. */
	Page<Post> findByDeletedAtIsNotNull(Pageable pageable);

}

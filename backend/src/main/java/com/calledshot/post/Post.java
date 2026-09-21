package com.calledshot.post;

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
import com.calledshot.vote.Votable;

/**
 * 게시글. 본문은 걸러 낸 HTML 과 검색에 쓰는 태그 뺀 글자를 함께 저장한다.
 * 조회·추천·댓글 수는 목록에 보여 주려고 글 행에 두며 글을 잠근 뒤 그 컬럼만 바꾸는 쿼리로 고친다(수정 시각은 그대로).
 */
@Getter
@Entity
@Table(name = "post")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity implements Votable {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private PostType type;

	@Column(nullable = false)
	private boolean pinned;

	@Column(nullable = false, length = 100)
	private String title;

	@Column(name = "content_html", nullable = false, columnDefinition = "MEDIUMTEXT")
	private String contentHtml;

	@Column(name = "content_text", nullable = false, columnDefinition = "MEDIUMTEXT")
	private String contentText;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User author;

	@Column(name = "view_count", nullable = false)
	private int viewCount;

	@Column(name = "up_count", nullable = false)
	private int upCount;

	@Column(name = "down_count", nullable = false)
	private int downCount;

	@Column(name = "comment_count", nullable = false)
	private int commentCount;

	@Column(nullable = false)
	private boolean hidden;

	@Column(name = "deleted_at")
	private LocalDateTime deletedAt;

	public static Post write(PostType type, User author, String title, String contentHtml, String contentText,
			boolean pinned) {
		Post post = new Post();
		post.type = type;
		post.author = author;
		post.edit(title, contentHtml, contentText, pinned);
		return post;
	}

	public void edit(String title, String contentHtml, String contentText, boolean pinned) {
		this.title = title;
		this.contentHtml = contentHtml;
		this.contentText = contentText;
		this.pinned = pinned;
	}

	/** 누구나 볼 수 있는 글(숨김·삭제 아님). */
	public boolean isPublic() {
		return !hidden && deletedAt == null;
	}

	public boolean isWrittenBy(Long userId) {
		return author.getId().equals(userId);
	}

	public void delete(LocalDateTime now) {
		this.deletedAt = now;
	}

	@Override
	public Long authorId() {
		return author.getId();
	}

}

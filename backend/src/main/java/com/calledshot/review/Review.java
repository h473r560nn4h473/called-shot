package com.calledshot.review;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.calledshot.comment.Commentable;
import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.image.Image;
import com.calledshot.menu.Menu;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.user.User;
import com.calledshot.vote.Votable;

/**
 * 가게 리뷰. 같은 가게에 여러 번(방문마다) 쓸 수 있다.
 * 영수증으로 방문을 인증하고 관리자가 승인해야 공개된다. 승인된 리뷰의 내용 수정은 바로 반영된다
 * (영수증은 방문 인증이지 내용 검수가 아니다).
 */
@Getter
@Entity
@Table(name = "review")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review extends BaseTimeEntity implements Votable, Commentable {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "restaurant_id", nullable = false)
	private Restaurant restaurant;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User author;

	@Column(nullable = false)
	private int rating;

	@Column(nullable = false, length = 2000)
	private String content;

	@Column(name = "visit_date", nullable = false)
	private LocalDate visitDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ApprovalStatus status;

	// 방문 인증용 영수증(비공개). 승인·반려 30일 뒤 지워지면 null.
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "receipt_image_id")
	private Image receipt;

	@Column(name = "reject_reason", length = 200)
	private String rejectReason;

	@Column(name = "reviewed_by")
	private Long reviewedBy;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	// 목록 표시·추천순 정렬용으로 리뷰 행에 함께 둔다. 표를 처리할 때 리뷰 행을 잠그고 바꾼다.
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

	// 먹은 메뉴. 나중에 메뉴가 삭제돼도 연결은 남겨 리뷰에 이름을 보여 준다.
	@ManyToMany
	@JoinTable(name = "review_menu",
			joinColumns = @JoinColumn(name = "review_id"),
			inverseJoinColumns = @JoinColumn(name = "menu_id"))
	@OrderBy("id")
	private Set<Menu> menus = new LinkedHashSet<>();

	/** 영수증과 함께 쓴 리뷰는 관리자가 확인할 때까지 승인 대기(PENDING)다. */
	public static Review write(Restaurant restaurant, User author, Image receipt, int rating, String content,
			LocalDate visitDate, List<Menu> menus) {
		Review review = new Review();
		review.restaurant = restaurant;
		review.author = author;
		review.receipt = receipt;
		review.status = ApprovalStatus.PENDING;
		review.edit(rating, content, visitDate, menus);
		return review;
	}

	public boolean isApproved() {
		return status == ApprovalStatus.APPROVED;
	}

	public boolean isRejected() {
		return status == ApprovalStatus.REJECTED;
	}

	public void replaceReceipt(Image receipt) {
		this.receipt = receipt;
	}

	/** 영수증과의 연결을 끊는다(이미지 자체는 호출한 쪽이 지운다). */
	public void detachReceipt() {
		this.receipt = null;
	}

	/** 누구나 볼 수 있는 리뷰(승인됐고 숨김·삭제 아님). 추천·댓글은 이런 리뷰에만 단다. */
	public boolean isPublic() {
		return isApproved() && !hidden && !isDeleted();
	}

	@Override
	public Long authorId() {
		return author.getId();
	}

	@Override
	public void changeVoteCounts(int upDelta, int downDelta) {
		this.upCount += upDelta;
		this.downCount += downDelta;
	}

	@Override
	public void changeCommentCount(int delta) {
		this.commentCount += delta;
	}

	public boolean isPending() {
		return status == ApprovalStatus.PENDING;
	}

	public void approve(Long adminId, LocalDateTime now) {
		this.status = ApprovalStatus.APPROVED;
		this.reviewedBy = adminId;
		this.reviewedAt = now;
	}

	public void reject(Long adminId, String reason, LocalDateTime now) {
		this.status = ApprovalStatus.REJECTED;
		this.rejectReason = reason;
		this.reviewedBy = adminId;
		this.reviewedAt = now;
	}

	/** 반려된 리뷰를 고쳐 다시 내면 처음처럼 승인 대기로 돌아간다. */
	public void resubmit() {
		this.status = ApprovalStatus.PENDING;
		this.rejectReason = null;
		this.reviewedBy = null;
		this.reviewedAt = null;
	}

	public void edit(int rating, String content, LocalDate visitDate, List<Menu> menus) {
		this.rating = rating;
		this.content = content;
		this.visitDate = visitDate;
		this.menus.clear();
		this.menus.addAll(menus);
		// 먹은 메뉴만 바꿔도 수정 시각이 갱신되게 한다(연관 목록 변경은 리뷰 행을 바꾸지 않는다).
		markModified();
	}

	public boolean isWrittenBy(Long userId) {
		return author.getId().equals(userId);
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public void delete(LocalDateTime now) {
		this.deletedAt = now;
	}

}

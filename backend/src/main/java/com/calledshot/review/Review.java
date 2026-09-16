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

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.menu.Menu;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.user.User;

/**
 * 가게 리뷰. 같은 가게에 여러 번(방문마다) 쓸 수 있다.
 * 작성하면 바로 공개(APPROVED)된다.
 */
@Getter
@Entity
@Table(name = "review")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review extends BaseTimeEntity {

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

	public static Review write(Restaurant restaurant, User author, int rating, String content, LocalDate visitDate,
			List<Menu> menus) {
		Review review = new Review();
		review.restaurant = restaurant;
		review.author = author;
		review.status = ApprovalStatus.APPROVED;
		review.edit(rating, content, visitDate, menus);
		return review;
	}

	public void edit(int rating, String content, LocalDate visitDate, List<Menu> menus) {
		this.rating = rating;
		this.content = content;
		this.visitDate = visitDate;
		this.menus.clear();
		this.menus.addAll(menus);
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

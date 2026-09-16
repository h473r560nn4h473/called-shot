package com.calledshot.menu.submission;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.image.Image;
import com.calledshot.menu.MenuDraft;
import com.calledshot.restaurant.Restaurant;

/**
 * 메뉴 신청 한 건: 메뉴판 사진 1장 + 그 사진에 있는 메뉴 여러 개.
 * 관리자가 메뉴별로 승인·반려하고 승인된 것만 가게 메뉴(menu)가 된다.
 */
@Getter
@Entity
@Table(name = "menu_submission")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MenuSubmission extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "restaurant_id", nullable = false)
	private Restaurant restaurant;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	// 메뉴판 사진. 오래돼서 정리했거나 관리자가 내리면 null.
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "image_id")
	private Image image;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ApprovalStatus status;

	@Column(name = "reject_reason", length = 200)
	private String rejectReason;

	@Column(name = "reviewed_by")
	private Long reviewedBy;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	@OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder")
	private List<MenuSubmissionItem> items = new ArrayList<>();

	public static MenuSubmission submit(Restaurant restaurant, Long userId, Image image, List<MenuDraft> drafts) {
		MenuSubmission submission = new MenuSubmission();
		submission.restaurant = restaurant;
		submission.userId = userId;
		submission.image = image;
		submission.status = ApprovalStatus.PENDING;
		submission.replaceItems(drafts);
		return submission;
	}

	public boolean isSubmittedBy(Long userId) {
		return this.userId.equals(userId);
	}

	public boolean isPending() {
		return status == ApprovalStatus.PENDING;
	}

	/** 관리자 처리 결과. 하나라도 승인되면 APPROVED 이고 모두 반려면 REJECTED. */
	public void complete(boolean anyApproved, String rejectReason, Long adminId, LocalDateTime now) {
		this.status = anyApproved ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED;
		this.rejectReason = rejectReason;
		this.reviewedBy = adminId;
		this.reviewedAt = now;
	}

	/** 사진과의 연결을 끊는다(사진 자체는 호출한 쪽이 지운다). */
	public void detachImage() {
		this.image = null;
	}

	public void replaceItems(List<MenuDraft> drafts) {
		items.clear();
		for (int i = 0; i < drafts.size(); i++) {
			items.add(MenuSubmissionItem.of(this, drafts.get(i), i));
		}
	}

}

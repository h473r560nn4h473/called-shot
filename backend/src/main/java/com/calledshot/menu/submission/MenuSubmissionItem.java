package com.calledshot.menu.submission;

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

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.menu.MenuDraft;

/** 신청한 메뉴 하나. 승인되면 menu_id 에 만들어진(또는 가격을 반영한) 메뉴를 기록한다. */
@Getter
@Entity
@Table(name = "menu_submission_item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MenuSubmissionItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "submission_id", nullable = false)
	private MenuSubmission submission;

	@Column(nullable = false, length = 50)
	private String name;

	private Integer price;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ApprovalStatus status;

	@Column(name = "menu_id")
	private Long menuId;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	void approve(Long menuId) {
		this.status = ApprovalStatus.APPROVED;
		this.menuId = menuId;
	}

	void reject() {
		this.status = ApprovalStatus.REJECTED;
	}

	static MenuSubmissionItem of(MenuSubmission submission, MenuDraft draft, int sortOrder) {
		MenuSubmissionItem item = new MenuSubmissionItem();
		item.submission = submission;
		item.name = draft.name();
		item.price = draft.price();
		item.status = ApprovalStatus.PENDING;
		item.sortOrder = sortOrder;
		return item;
	}

}

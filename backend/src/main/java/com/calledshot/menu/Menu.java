package com.calledshot.menu;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import com.calledshot.restaurant.Restaurant;

@Getter
@Entity
@Table(name = "menu")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Menu extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "restaurant_id", nullable = false)
	private Restaurant restaurant;

	@Column(nullable = false, length = 50)
	private String name;

	private Integer price;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(nullable = false)
	private boolean hidden;

	@Column(name = "deleted_at")
	private LocalDateTime deletedAt;

	// 같은 메뉴인지 비교하는 키(DB가 이름에서 만드는 생성 컬럼이고 삭제된 메뉴는 null). 읽기만 한다.
	@Column(name = "name_key", insertable = false, updatable = false)
	private String nameKey;

	/** 관리자가 승인한 메뉴. createdBy 는 신청한 회원. */
	public static Menu register(Restaurant restaurant, String name, Integer price, Long createdBy) {
		Menu menu = new Menu();
		menu.restaurant = restaurant;
		menu.name = name;
		menu.price = price;
		menu.createdBy = createdBy;
		return menu;
	}

	public void changePrice(Integer price) {
		this.price = price;
	}

	public void update(String name, Integer price) {
		this.name = name;
		this.price = price;
	}

	/** 숨긴 메뉴를 다시 보이게 한다(관리자가 같은 메뉴를 다시 승인했을 때). */
	public void show() {
		this.hidden = false;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public void delete(LocalDateTime now) {
		this.deletedAt = now;
	}

}

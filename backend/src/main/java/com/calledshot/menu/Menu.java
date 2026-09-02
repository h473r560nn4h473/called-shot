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

	@Getter(AccessLevel.NONE)
	@Column(nullable = false)
	private boolean hidden;

	@Column(name = "deleted_at")
	private LocalDateTime deletedAt;

	public boolean isHidden() {
		return hidden;
	}

}

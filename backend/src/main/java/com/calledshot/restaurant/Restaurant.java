package com.calledshot.restaurant;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.global.geo.GeoPoint;

@Getter
@Entity
@Table(name = "restaurant")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Restaurant extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private RestaurantSource source;

	/** 공공데이터의 상가업소번호. 회원 제보로 생긴 가게는 비어 있다. */
	@Column(name = "source_id", length = 40)
	private String sourceId;

	@Column(nullable = false, length = 100)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "food_group", nullable = false, length = 20)
	private FoodGroup foodGroup;

	@Column(name = "category_name", nullable = false, length = 100)
	private String categoryName;

	@Column(length = 200)
	private String address;

	@Column(name = "road_address", length = 200)
	private String roadAddress;

	@Column(nullable = false, precision = 10, scale = 7)
	private BigDecimal lat;

	@Column(nullable = false, precision = 10, scale = 7)
	private BigDecimal lng;

	@Column(nullable = false)
	private boolean hidden;

	@Column(name = "hidden_reason", length = 200)
	private String hiddenReason;

	/** 회원 제보로 고친 적 있으면 다시 가져올 때 이름·종류·주소·좌표를 덮어쓰지 않는다. */
	@Column(name = "updated_by_member", nullable = false)
	private boolean updatedByMember;

	public GeoPoint point() {
		return new GeoPoint(lat.doubleValue(), lng.doubleValue());
	}

}

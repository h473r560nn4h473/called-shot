package com.calledshot.restaurant;

import java.math.BigDecimal;
import java.math.RoundingMode;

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

import org.hibernate.annotations.DynamicUpdate;

import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.global.geo.GeoPoint;

/**
 * 가게. 고친 칸만 UPDATE 하도록 해서(DynamicUpdate) 회원 제보 반영이 그사이 숨김(setHidden)한 값을
 * 읽어 둔 옛 값으로 되돌리지 않게 한다.
 */
@Getter
@Entity
@DynamicUpdate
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

	/** 회원이 제보한 새 가게를 만든다. */
	public static Restaurant fromMember(String name, FoodGroup group, String categoryName, String address,
			String roadAddress, GeoPoint point) {
		Restaurant restaurant = new Restaurant();
		restaurant.source = RestaurantSource.MEMBER;
		restaurant.name = name;
		restaurant.foodGroup = group;
		restaurant.categoryName = categoryName;
		restaurant.address = address;
		restaurant.roadAddress = roadAddress;
		restaurant.lat = toCoordinate(point.lat());
		restaurant.lng = toCoordinate(point.lng());
		return restaurant;
	}

	/** 회원 제보(정보 수정)를 반영한다. 비어 있는 칸은 그대로 두고 종류를 바꾸면 업종 이름도 종류 이름으로 바꾼다. */
	public void applyMemberUpdate(String name, FoodGroup group, String address, String roadAddress, GeoPoint point) {
		if (name != null) {
			this.name = name;
		}
		if (group != null) {
			this.foodGroup = group;
			this.categoryName = group.label();
		}
		if (address != null) {
			this.address = address;
		}
		if (roadAddress != null) {
			this.roadAddress = roadAddress;
		}
		if (point != null) {
			this.lat = toCoordinate(point.lat());
			this.lng = toCoordinate(point.lng());
		}
		this.updatedByMember = true;
	}

	private static BigDecimal toCoordinate(double value) {
		return BigDecimal.valueOf(value).setScale(7, RoundingMode.HALF_UP);
	}

	public GeoPoint point() {
		return new GeoPoint(lat.doubleValue(), lng.doubleValue());
	}

}

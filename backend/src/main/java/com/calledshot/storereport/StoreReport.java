package com.calledshot.storereport;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;

/**
 * 회원의 가게 제보 한 건. 새 가게는 이름·종류·주소(와 그 좌표)가 모두 있고 정보 수정은 바꿀 칸만 있으며
 * 폐업은 대상 가게와 증거 사진(image 표)만 있다.
 */
@Getter
@Entity
@Table(name = "store_report")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreReport extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private StoreReportType type;

	// 폐업·정보 수정의 대상 가게. 새 가게 제보는 비어 있다.
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "restaurant_id")
	private Restaurant restaurant;

	@Column(length = 100)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "food_group", length = 20)
	private FoodGroup foodGroup;

	// 회원이 적은 주소 그대로. lat·lng 는 제보할 때 이 주소로 찾은 좌표다.
	@Column(length = 200)
	private String address;

	@Column(precision = 10, scale = 7)
	private BigDecimal lat;

	@Column(precision = 10, scale = 7)
	private BigDecimal lng;

	@Column(length = 500)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ApprovalStatus status;

	@Column(name = "reject_reason", length = 200)
	private String rejectReason;

	@Column(name = "reviewed_by")
	private Long reviewedBy;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	public static StoreReport newStore(Long userId, String name, FoodGroup group, String address, GeoPoint point,
			String description) {
		StoreReport report = create(userId, StoreReportType.NEW, null, description);
		report.name = name;
		report.foodGroup = group;
		report.setAddress(address, point);
		return report;
	}

	public static StoreReport closure(Long userId, Restaurant restaurant, String description) {
		return create(userId, StoreReportType.CLOSURE, restaurant, description);
	}

	/** 바꾸지 않는 칸은 null. 주소를 바꾸면 point 도 함께 준다. */
	public static StoreReport update(Long userId, Restaurant restaurant, String name, FoodGroup group, String address,
			GeoPoint point, String description) {
		StoreReport report = create(userId, StoreReportType.UPDATE, restaurant, description);
		report.name = name;
		report.foodGroup = group;
		if (address != null) {
			report.setAddress(address, point);
		}
		return report;
	}

	private static StoreReport create(Long userId, StoreReportType type, Restaurant restaurant, String description) {
		StoreReport report = new StoreReport();
		report.userId = userId;
		report.type = type;
		report.restaurant = restaurant;
		report.description = description;
		report.status = ApprovalStatus.PENDING;
		return report;
	}

	private void setAddress(String address, GeoPoint point) {
		this.address = address;
		this.lat = BigDecimal.valueOf(point.lat()).setScale(7, RoundingMode.HALF_UP);
		this.lng = BigDecimal.valueOf(point.lng()).setScale(7, RoundingMode.HALF_UP);
	}

	/** 주소를 적지 않았으면 null. */
	public GeoPoint point() {
		return lat == null ? null : new GeoPoint(lat.doubleValue(), lng.doubleValue());
	}

	public boolean isSubmittedBy(Long userId) {
		return this.userId.equals(userId);
	}

	public boolean isPending() {
		return status == ApprovalStatus.PENDING;
	}

	/** 새 가게 제보는 승인할 때 만든 가게를 함께 기록한다(알림에서 그 가게로 보내기 위해). */
	public void approve(Restaurant created, Long adminId, LocalDateTime now) {
		if (type == StoreReportType.NEW) {
			this.restaurant = created;
		}
		complete(ApprovalStatus.APPROVED, null, adminId, now);
	}

	public void reject(String reason, Long adminId, LocalDateTime now) {
		complete(ApprovalStatus.REJECTED, reason, adminId, now);
	}

	private void complete(ApprovalStatus status, String rejectReason, Long adminId, LocalDateTime now) {
		this.status = status;
		this.rejectReason = rejectReason;
		this.reviewedBy = adminId;
		this.reviewedAt = now;
	}

}

package com.calledshot.storereport.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.storereport.StoreReport;
import com.calledshot.storereport.StoreReportType;

/**
 * 관리자 심사 목록의 한 줄. 지금 가게 정보(restaurant*)와 제보 내용(name·foodGroup·address·lat·lng)을 나란히 보여 준다.
 * evidenceIds 는 증거 사진 id(관리자 API 로만 받는다).
 */
public record AdminStoreReportResponse(
		Long id,
		StoreReportType type,
		ApprovalStatus status,
		Long userId,
		String nickname,
		Long restaurantId,
		String restaurantName,
		FoodGroup restaurantFoodGroup,
		String restaurantAddress,
		String name,
		FoodGroup foodGroup,
		String address,
		Double lat,
		Double lng,
		String description,
		String rejectReason,
		List<Long> evidenceIds,
		LocalDateTime createdAt) {

	public static AdminStoreReportResponse of(StoreReport report, String nickname, List<Long> evidenceIds) {
		Restaurant restaurant = report.getRestaurant();
		return new AdminStoreReportResponse(
				report.getId(),
				report.getType(),
				report.getStatus(),
				report.getUserId(),
				nickname,
				restaurant == null ? null : restaurant.getId(),
				restaurant == null ? null : restaurant.getName(),
				restaurant == null ? null : restaurant.getFoodGroup(),
				restaurant == null ? null
						: restaurant.getRoadAddress() != null ? restaurant.getRoadAddress() : restaurant.getAddress(),
				report.getName(),
				report.getFoodGroup(),
				report.getAddress(),
				report.getLat() == null ? null : report.getLat().doubleValue(),
				report.getLng() == null ? null : report.getLng().doubleValue(),
				report.getDescription(),
				report.getRejectReason(),
				evidenceIds,
				report.getCreatedAt());
	}

}

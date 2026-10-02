package com.calledshot.storereport.dto;

import java.time.LocalDateTime;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.storereport.StoreReport;
import com.calledshot.storereport.StoreReportType;

/** 내 제보 목록의 한 줄. evidenceCount 는 남아 있는 증거 사진 수(처리 30일 뒤 지운다). */
public record StoreReportResponse(
		Long id,
		StoreReportType type,
		ApprovalStatus status,
		Long restaurantId,
		String restaurantName,
		String name,
		FoodGroup foodGroup,
		String address,
		String description,
		String rejectReason,
		int evidenceCount,
		LocalDateTime createdAt) {

	public static StoreReportResponse of(StoreReport report, int evidenceCount) {
		return new StoreReportResponse(
				report.getId(),
				report.getType(),
				report.getStatus(),
				report.getRestaurant() == null ? null : report.getRestaurant().getId(),
				report.getRestaurant() == null ? null : report.getRestaurant().getName(),
				report.getName(),
				report.getFoodGroup(),
				report.getAddress(),
				report.getDescription(),
				report.getRejectReason(),
				evidenceCount,
				report.getCreatedAt());
	}

}

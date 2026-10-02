package com.calledshot.storereport.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.calledshot.restaurant.FoodGroup;
import com.calledshot.storereport.StoreReportType;

/**
 * 가게 제보 내용. 증거 사진은 같은 요청의 evidence 파트로 따로 받는다.
 * 종류마다 필요한 칸이 달라서 서비스에서 확인한다. 새 가게는 이름·종류·주소이고 폐업은 가게이며 정보 수정은 가게와 바꿀 칸이다.
 */
public record StoreReportRequest(
		@NotNull(message = "필수 값입니다.")
		StoreReportType type,

		Long restaurantId,

		@Size(max = 100, message = "100자까지 입력할 수 있습니다.")
		String name,

		FoodGroup foodGroup,

		@Size(max = 200, message = "200자까지 입력할 수 있습니다.")
		String address,

		@Size(max = 500, message = "500자까지 입력할 수 있습니다.")
		String description) {
}

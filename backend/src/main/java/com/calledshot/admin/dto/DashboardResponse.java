package com.calledshot.admin.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 대시보드. daily* 는 오늘을 포함한 days 일(오래된 날부터이고 0건인 날도 포함)이고 top* 는 같은 기간의 많이 뽑힌 순 10개.
 * pendingReports 는 처리 전 신고가 모인 대상 수이고 publicReviews·posts 는 지금 공개된 수.
 */
public record DashboardResponse(
		int days,
		List<DailyCount> dailySignups,
		List<DailyCount> dailyPicks,
		List<TopRestaurant> topRestaurants,
		List<TopMenu> topMenus,
		long pendingReviews,
		long pendingReports,
		long publicReviews,
		long posts) {

	public record DailyCount(LocalDate date, long count) {
	}

	public record TopRestaurant(Long id, String name, long pickCount) {
	}

	public record TopMenu(Long id, String name, Long restaurantId, String restaurantName, long pickCount) {
	}

}

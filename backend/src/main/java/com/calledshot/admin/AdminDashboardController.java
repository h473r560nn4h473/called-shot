package com.calledshot.admin;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.admin.dto.DashboardResponse;

@RestController
@RequiredArgsConstructor
public class AdminDashboardController {

	private final DashboardService dashboardService;

	/** days: 7 또는 30(오늘 포함). */
	@GetMapping("/api/admin/dashboard")
	public DashboardResponse dashboard(@RequestParam(defaultValue = "7") int days) {
		return dashboardService.summary(days);
	}

}

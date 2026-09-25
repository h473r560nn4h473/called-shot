package com.calledshot.report;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.report.dto.ReportRequest;
import com.calledshot.report.dto.ReportResponse;

@RestController
@RequiredArgsConstructor
public class ReportController {

	private final ReportService reportService;

	@PostMapping("/api/reports")
	@ResponseStatus(HttpStatus.CREATED)
	public ReportResponse report(@AuthenticationPrincipal AuthUser authUser, @Valid @RequestBody ReportRequest request) {
		return reportService.report(authUser.id(), request);
	}

}

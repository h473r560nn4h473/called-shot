package com.calledshot.storereport;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.storereport.dto.StoreReportRequest;
import com.calledshot.storereport.dto.StoreReportResponse;

@RestController
@RequiredArgsConstructor
public class StoreReportController {

	private final StoreReportService storeReportService;

	/** 제보 내용(request 는 JSON)과 증거 사진(evidence 는 0~3장)을 한 요청에 담아 보낸다. */
	@PostMapping(path = "/api/store-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public StoreReportResponse submit(@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestPart("request") StoreReportRequest request,
			@RequestPart(name = "evidence", required = false) List<MultipartFile> evidence) {
		return storeReportService.submit(authUser.id(), request, evidence);
	}

	@GetMapping("/api/users/me/store-reports")
	public PageResponse<StoreReportResponse> myReports(@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return storeReportService.myReports(authUser.id(), PageRequest.of(page, size));
	}

	@DeleteMapping("/api/store-reports/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void cancel(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		storeReportService.cancel(authUser.id(), id);
	}

}

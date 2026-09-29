package com.calledshot.restaurant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.restaurant.dto.AdminRestaurantResponse;
import com.calledshot.restaurant.dto.HideRestaurantRequest;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/restaurants")
public class AdminRestaurantController {

	private final AdminRestaurantService adminRestaurantService;

	@GetMapping
	public PageResponse<AdminRestaurantResponse> search(
			@RequestParam(required = false) @Size(max = 50, message = "검색어는 50자 이하로 입력해 주세요.") String q,
			@RequestParam(required = false) Boolean hidden,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return adminRestaurantService.search(q, hidden, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
	}

	@PostMapping("/{id}/hide")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void hide(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody HideRestaurantRequest request) {
		adminRestaurantService.hide(authUser.id(), id, request.reason());
	}

	@PostMapping("/{id}/unhide")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unhide(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		adminRestaurantService.unhide(authUser.id(), id);
	}

}

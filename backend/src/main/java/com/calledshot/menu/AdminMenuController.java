package com.calledshot.menu;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.menu.dto.MenuResponse;
import com.calledshot.menu.submission.dto.MenuItemRequest;

/** 승인된 메뉴의 수정·삭제는 관리자만 한다(/api/admin/** 은 ADMIN 만 통과). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/menus")
public class AdminMenuController {

	private final MenuService menuService;

	@PutMapping("/{id}")
	public MenuResponse update(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody MenuItemRequest request) {
		return MenuResponse.from(menuService.update(authUser.id(), id, request.name(), request.price()));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		menuService.delete(authUser.id(), id);
	}

}

package com.calledshot.pick;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.pick.dto.PickRequest;
import com.calledshot.pick.dto.PickResponse;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/picks")
public class PickController {

	private final PickService pickService;

	@GetMapping
	/** 비회원도 쓸 수 있다. 로그인 상태면 뽑기 기록에 회원 id를 남긴다. */
	public PickResponse pick(@Valid @ModelAttribute PickRequest request, @AuthenticationPrincipal AuthUser authUser) {
		return pickService.pick(request, authUser == null ? null : authUser.id());
	}

}

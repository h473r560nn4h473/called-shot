package com.calledshot.pick;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.pick.dto.PickRequest;
import com.calledshot.pick.dto.PickResponse;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/picks")
public class PickController {

	private final PickService pickService;

	@GetMapping
	public PickResponse pick(@Valid @ModelAttribute PickRequest request) {
		return pickService.pick(request);
	}

}

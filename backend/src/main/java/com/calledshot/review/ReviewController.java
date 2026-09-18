package com.calledshot.review;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.review.dto.ReviewRequest;
import com.calledshot.review.dto.ReviewResponse;

@RestController
@RequiredArgsConstructor
public class ReviewController {

	private final ReviewService reviewService;

	@PostMapping("/api/restaurants/{restaurantId}/reviews")
	@ResponseStatus(HttpStatus.CREATED)
	public ReviewResponse write(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long restaurantId,
			@Valid @RequestBody ReviewRequest request) {
		return reviewService.write(authUser.id(), restaurantId, request);
	}

	@PutMapping("/api/reviews/{id}")
	public ReviewResponse edit(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody ReviewRequest request) {
		return reviewService.edit(authUser.id(), id, request);
	}

	@DeleteMapping("/api/reviews/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		reviewService.delete(authUser.id(), id);
	}

}

package com.calledshot.review;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.review.dto.ReviewRequest;
import com.calledshot.review.dto.ReviewResponse;

@RestController
@RequiredArgsConstructor
public class ReviewController {

	private final ReviewService reviewService;

	/** 로그인하지 않아도 볼 수 있다. 로그인했으면 리뷰마다 내가 누른 표(myVote)도 함께 준다. */
	@GetMapping("/api/restaurants/{restaurantId}/reviews")
	public PageResponse<ReviewResponse> list(@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long restaurantId,
			@RequestParam(defaultValue = "latest") String sort,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
		return reviewService.listOf(restaurantId, ReviewSort.from(sort), authUser == null ? null : authUser.id(),
				PageRequest.of(page, size));
	}

	@GetMapping("/api/users/me/reviews")
	public PageResponse<ReviewResponse> myReviews(@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
		return reviewService.myReviews(authUser.id(), PageRequest.of(page, size));
	}

	/** 목록의 쪽수와 상관없이 내 리뷰 하나를 읽는다(대기·반려 포함). */
	@GetMapping("/api/users/me/reviews/{id}")
	public ReviewResponse myReview(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		return reviewService.myReview(authUser.id(), id);
	}

	/** 내용(request 는 JSON) + 영수증(receipt 는 필수) + 사진(photos 는 0~5장)을 한 요청에 담아 보낸다. */
	@PostMapping(path = "/api/restaurants/{restaurantId}/reviews", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ReviewResponse write(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long restaurantId,
			@Valid @RequestPart("request") ReviewRequest request,
			@RequestPart("receipt") MultipartFile receipt,
			@RequestPart(name = "photos", required = false) List<MultipartFile> photos) {
		return reviewService.write(authUser.id(), restaurantId, request, receipt, photos);
	}

	/** 영수증은 바꿀 때만(반려 후 재제출 등) 보내고 사진은 새로 붙일 것만 보낸다. 남길 기존 사진은 request.keepPhotoIds. */
	@PutMapping(path = "/api/reviews/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ReviewResponse edit(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestPart("request") ReviewRequest request,
			@RequestPart(name = "receipt", required = false) MultipartFile receipt,
			@RequestPart(name = "photos", required = false) List<MultipartFile> photos) {
		return reviewService.edit(authUser.id(), id, request, receipt, photos);
	}

	@DeleteMapping("/api/reviews/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		reviewService.delete(authUser.id(), id);
	}

}

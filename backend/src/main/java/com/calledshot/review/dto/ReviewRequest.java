package com.calledshot.review.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 리뷰 내용. 영수증(receipt)·사진(photos) 파일은 같은 요청의 다른 파트로 받는다.
 * menuIds 는 이 가게의 승인된 메뉴 중 먹은 것. keepPhotoIds 는 수정할 때 남길 기존 사진(이 순서로 보여 준다).
 */
public record ReviewRequest(
		@NotNull(message = "별점을 선택해 주세요.")
		@Min(value = 1, message = "별점은 1~5점입니다.")
		@Max(value = 5, message = "별점은 1~5점입니다.")
		Integer rating,

		@NotBlank(message = "후기 내용을 입력해 주세요.")
		@Size(max = 2000, message = "후기는 2000자 이하로 입력해 주세요.")
		String content,

		@NotNull(message = "방문일을 입력해 주세요.")
		LocalDate visitDate,

		@Size(max = 10, message = "먹은 메뉴는 10개까지 고를 수 있습니다.")
		List<@NotNull Long> menuIds,

		@Size(max = 5, message = "사진은 5장까지 올릴 수 있습니다.")
		List<@NotNull Long> keepPhotoIds) {

	public ReviewRequest {
		menuIds = menuIds == null ? List.of() : menuIds;
		keepPhotoIds = keepPhotoIds == null ? List.of() : keepPhotoIds;
	}

}

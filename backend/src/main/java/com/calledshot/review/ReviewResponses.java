package com.calledshot.review;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageRepository;
import com.calledshot.review.dto.ReviewResponse;

/** 리뷰를 응답으로 바꾼다. 사진은 리뷰마다 따로 읽지 않고 한 페이지 분량을 한 번에 읽는다. */
@Component
@RequiredArgsConstructor
public class ReviewResponses {

	private final ImageRepository imageRepository;

	public ReviewResponse of(Review review) {
		return ReviewResponse.of(review,
				imageRepository.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.REVIEW, review.getId()));
	}

	public PageResponse<ReviewResponse> page(Page<Review> page) {
		return page(page, (review, response) -> response);
	}

	/** 리뷰 응답을 감싸 다른 응답(관리자용 등)을 만들 때 쓴다. */
	public <T> PageResponse<T> page(Page<Review> page, BiFunction<Review, ReviewResponse, T> wrap) {
		Map<Long, List<Image>> photos = imageRepository.findByPurposeAndTargetIdInOrderBySortOrderAsc(
						ImagePurpose.REVIEW, page.getContent().stream().map(Review::getId).toList()).stream()
				.collect(Collectors.groupingBy(Image::getTargetId));
		return PageResponse.of(page, review -> wrap.apply(review,
				ReviewResponse.of(review, photos.getOrDefault(review.getId(), List.of()))));
	}

}

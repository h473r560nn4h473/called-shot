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
import com.calledshot.vote.VoteService;
import com.calledshot.vote.VoteTargetType;
import com.calledshot.vote.VoteType;

/**
 * 리뷰를 응답으로 바꾼다. 사진과 "내가 누른 표"는 리뷰마다 따로 읽지 않고 한 페이지 분량을 한 번에 읽는다.
 */
@Component
@RequiredArgsConstructor
public class ReviewResponses {

	private final ImageRepository imageRepository;
	private final VoteService voteService;

	/** 리뷰 하나(작성·수정 결과 등). 작성자 본인이 보는 것이라 내 표는 없다(자기 글에는 추천할 수 없다). */
	public ReviewResponse of(Review review) {
		return ReviewResponse.of(review,
				imageRepository.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.REVIEW, review.getId()), null);
	}

	/** viewerId 는 보는 사람(로그인 안 했으면 null). */
	public PageResponse<ReviewResponse> page(Page<Review> page, Long viewerId) {
		return page(page, viewerId, (review, response) -> response);
	}

	/** 리뷰 응답을 감싸 다른 응답(관리자용 등)을 만들 때 쓴다. */
	public <T> PageResponse<T> page(Page<Review> page, Long viewerId, BiFunction<Review, ReviewResponse, T> wrap) {
		List<Long> ids = page.getContent().stream().map(Review::getId).toList();
		Map<Long, List<Image>> photos = imageRepository
				.findByPurposeAndTargetIdInOrderBySortOrderAsc(ImagePurpose.REVIEW, ids).stream()
				.collect(Collectors.groupingBy(Image::getTargetId));
		Map<Long, VoteType> myVotes = voteService.myVotes(VoteTargetType.REVIEW, viewerId, ids);
		return PageResponse.of(page, review -> wrap.apply(review, ReviewResponse.of(review,
				photos.getOrDefault(review.getId(), List.of()), myVotes.get(review.getId()))));
	}

}

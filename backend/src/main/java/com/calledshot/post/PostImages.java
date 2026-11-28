package com.calledshot.post;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageRepository;
import com.calledshot.image.ImageService;
import com.calledshot.image.ProcessedImage;

/**
 * 게시글 본문 이미지. 에디터에서 올린 이미지는 처음엔 어느 글에도 붙지 않은 상태로 저장되고
 * 글을 저장할 때 본문에 실제로 들어간 것만 그 글에 붙는다.
 * 본문에 넣을 수 있는 이미지는 글쓴이가 올렸고 아직 다른 글에 붙지 않은 것뿐이다(남의 이미지 주소를 넣어도 빠진다).
 * 이미지 행을 잠그므로 이 클래스를 부르는 트랜잭션은 READ COMMITTED 여야 잠근 뒤 최신 상태를 읽는다.
 */
@Component
@RequiredArgsConstructor
class PostImages {

	static final int MAX_IMAGES = 10;
	/** 글에 붙지 않은 채 하루에 올릴 수 있는 이미지 수(디스크를 채우는 것을 막는다). */
	static final int MAX_UNATTACHED_PER_DAY = 30;
	/** 글에 붙였든 아니든 하루에 올릴 수 있는 이미지 수. 올리고 글에 붙이기를 되풀이해 디스크를 채우는 것을 막는다. */
	static final int MAX_PER_DAY = 100;
	/** 본문 사진도 일반 사진과 같은 크기(긴 변 1600px)로 저장한다. */
	static final int IMAGE_MAX_EDGE = 1600;

	private final HtmlSanitizer htmlSanitizer;
	private final ImageService imageService;
	private final ImageRepository imageRepository;
	private final Clock clock;

	/** 글에 붙지 않은 이미지를 하루에 너무 많이 올리면 거절한다(아무도 안 쓰는 파일로 디스크가 차는 것을 막는다). */
	void checkUploadLimit(Long userId) {
		long recentUnattached = imageRepository.countByUploaderIdAndPurposeAndTargetIdIsNullAndCreatedAtAfter(userId,
				ImagePurpose.POST, LocalDateTime.now(clock).minusDays(1));
		if (recentUnattached >= MAX_UNATTACHED_PER_DAY
				|| imageRepository.countByUploaderIdAndPurposeAndCreatedAtAfter(userId, ImagePurpose.POST,
						LocalDateTime.now(clock).minusDays(1)) >= MAX_PER_DAY) {
			throw new BusinessException(ErrorCode.TOO_MANY_UPLOADS);
		}
	}

	/** 트랜잭션 밖에서 부른다(ImageService.prepare 참고). */
	ProcessedImage prepare(MultipartFile file) {
		return imageService.prepare(file, IMAGE_MAX_EDGE);
	}

	Image upload(Long userId, ProcessedImage image) {
		checkUploadLimit(userId);
		return imageService.store(image, ImagePurpose.POST, userId);
	}

	/**
	 * 본문을 걸러 내고 쓸 수 없는 이미지는 지운다. postId 는 수정할 때 그 글이고(이미 이 글에 붙은 이미지는 계속 쓸 수 있다)
	 * 새 글이면 null. 걸러 낸 뒤 글자도 이미지도 없으면 빈 글로 보고 거절한다.
	 */
	HtmlSanitizer.Result sanitize(String html, Long authorId, Long postId) {
		HtmlSanitizer.Result first = htmlSanitizer.sanitize(html);
		// 본문의 이미지 행을 잠그고 확인한다. 같은 이미지가 든 글이 동시에 저장되면 늦은 쪽은 먼저 붙은 글을 보고 그 이미지를 뺀다.
		List<Image> candidates = first.imagePaths().isEmpty()
				? List.of()
				: imageRepository.findForUpdate(ImagePurpose.POST, first.imagePaths());
		Set<String> usable = candidates.stream()
				.filter(image -> image.getUploaderId().equals(authorId))
				.filter(image -> image.getTargetId() == null || image.getTargetId().equals(postId))
				.map(Image::getStoredPath)
				.collect(Collectors.toSet());
		HtmlSanitizer.Result content = usable.containsAll(first.imagePaths())
				? first
				: htmlSanitizer.sanitize(html, usable::contains);
		if (content.imagePaths().size() > MAX_IMAGES) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "본문 이미지는 " + MAX_IMAGES + "장까지 넣을 수 있습니다.");
		}
		if (content.text().isBlank() && content.imagePaths().isEmpty()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "내용을 입력해 주세요.");
		}
		return content;
	}

	/** 본문에 남은 이미지를 이 글에 붙이고(본문 순서대로) 본문에서 빠진 이 글의 이미지는 지운다. */
	void sync(Long postId, List<String> imagePaths) {
		Map<String, Image> attached = new HashMap<>(imageRepository
				.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.POST, postId).stream()
				.collect(Collectors.toMap(Image::getStoredPath, Function.identity())));
		Map<String, Image> inContent = imageRepository.findByPurposeAndStoredPathIn(ImagePurpose.POST, imagePaths)
				.stream()
				.collect(Collectors.toMap(Image::getStoredPath, Function.identity()));
		for (int i = 0; i < imagePaths.size(); i++) {
			inContent.get(imagePaths.get(i)).attachTo(postId, i);
			attached.remove(imagePaths.get(i));
		}
		attached.values().forEach(imageService::delete);
	}

	void deleteAllOf(Long postId) {
		imageRepository.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.POST, postId)
				.forEach(imageService::delete);
	}

}

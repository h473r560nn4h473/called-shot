package com.calledshot.post;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageRepository;
import com.calledshot.image.ImageService;

/**
 * 에디터에서 올렸지만 끝내 글에 들어가지 않은 이미지(글을 안 쓰고 나갔거나 본문에서 지운 경우)를 지운다.
 * 글을 쓰는 중일 수 있으므로 올린 지 24시간이 지난 것만 지운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PostImageCleaner {

	static final int KEEP_HOURS = 24;
	private static final int BATCH_SIZE = 100;

	private final ImageRepository imageRepository;
	private final ImageService imageService;
	private final EntityManager entityManager;

	/**
	 * 지운 개수를 돌려준다. 한 번에 최대 100장씩 처리한다.
	 * 후보를 고른 뒤 글 저장이 그 이미지를 붙였을 수 있으므로 행을 잠그고 다시 읽어 아직 안 붙은 것만 지운다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public int deleteUnattached(LocalDateTime now) {
		List<Image> candidates = imageRepository.findUnattachedBefore(ImagePurpose.POST,
				now.minusHours(KEEP_HOURS), PageRequest.of(0, BATCH_SIZE));
		int deleted = 0;
		for (Image image : candidates) {
			entityManager.refresh(image, LockModeType.PESSIMISTIC_WRITE);
			if (image.getTargetId() == null) {
				imageService.delete(image);
				deleted++;
			}
		}
		if (deleted > 0) {
			log.info("글에 붙지 않은 게시글 이미지 {}장 삭제", deleted);
		}
		return deleted;
	}

}

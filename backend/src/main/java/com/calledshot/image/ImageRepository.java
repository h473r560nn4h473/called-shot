package com.calledshot.image;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ImageRepository extends JpaRepository<Image, Long> {

	/** 한 대상(리뷰 등)에 붙은 이미지들을 보여 줄 순서대로. */
	List<Image> findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose purpose, Long targetId);

	/** 목록 한 페이지의 대상들에 붙은 이미지를 한 번에 읽는다(대상마다 따로 읽지 않도록). */
	List<Image> findByPurposeAndTargetIdInOrderBySortOrderAsc(ImagePurpose purpose, Collection<Long> targetIds);

}

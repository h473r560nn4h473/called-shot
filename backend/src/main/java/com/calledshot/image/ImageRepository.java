package com.calledshot.image;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ImageRepository extends JpaRepository<Image, Long> {

	/** 한 대상(리뷰 등)에 붙은 이미지들을 보여 줄 순서대로. */
	List<Image> findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose purpose, Long targetId);

	List<Image> findByPurposeAndStoredPathIn(ImagePurpose purpose, Collection<String> storedPaths);

	/** 같은 이미지를 두 요청이 동시에 붙이지 못하도록 행을 잠그고 읽는다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT i FROM Image i WHERE i.purpose = :purpose AND i.storedPath IN :storedPaths")
	List<Image> findForUpdate(ImagePurpose purpose, Collection<String> storedPaths);

	long countByUploaderIdAndPurposeAndTargetIdIsNullAndCreatedAtAfter(Long uploaderId, ImagePurpose purpose,
			LocalDateTime after);

	long countByUploaderIdAndPurposeAndCreatedAtAfter(Long uploaderId, ImagePurpose purpose, LocalDateTime after);

	/** 어디에도 붙지 않은 채(target_id 없음) 기준 시각보다 먼저 올라온 이미지. */
	@Query("SELECT i FROM Image i WHERE i.purpose = :purpose AND i.targetId IS NULL AND i.createdAt < :before"
			+ " ORDER BY i.id")
	List<Image> findUnattachedBefore(ImagePurpose purpose, LocalDateTime before, Pageable pageable);

	/** 목록 한 페이지의 대상들에 붙은 이미지를 한 번에 읽는다(대상마다 따로 읽지 않도록). */
	List<Image> findByPurposeAndTargetIdInOrderBySortOrderAsc(ImagePurpose purpose, Collection<Long> targetIds);

}

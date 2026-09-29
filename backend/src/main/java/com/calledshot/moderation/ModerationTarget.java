package com.calledshot.moderation;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.calledshot.global.error.ErrorCode;

/**
 * 신고·관리자 숨김·삭제를 받는 콘텐츠. 종류마다 하나씩 둔다(예: 리뷰는 review 패키지).
 * 신고는 ReportService 에서 하고 관리자 처리는 ReportAdminService·ContentModerationService 에서 공통으로 한다.
 */
public interface ModerationTarget {

	ModerationTargetType type();

	/** 대상이 없거나 볼 수 없을 때 쓰는 오류(예: REVIEW_NOT_FOUND). */
	ErrorCode notFound();

	/** 숨김·삭제와 신고 수 세기가 겹치지 않도록 대상 행을 잠그고 지금 상태를 읽는다. 행이 없으면 빈 값. */
	Optional<ModeratedContent> lock(Long targetId);

	/** lock 으로 잠근 뒤에 부른다. 수정 시각은 그대로 둔다. */
	void hide(Long targetId);

	/** lock 으로 잠근 뒤에 부른다. 수정 시각은 그대로 둔다. */
	void unhide(Long targetId);

	/** lock 으로 잠근 뒤 아직 지우지 않은 대상에만 부른다. 행은 남기고 삭제 표시만 한다. */
	void delete(Long targetId);

	/** 관리자 목록용. 없는 id 는 결과에서 빠진다. */
	Map<Long, ModeratedContent> findAll(Collection<Long> targetIds);

	/** 관리자 목록. 정렬은 pageable 을 따른다. */
	Page<ModeratedContent> list(ContentFilter filter, Pageable pageable);

}

package com.calledshot.report;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import com.calledshot.global.error.ErrorCode;

/** 대상 종류마다 하나씩 둔다(예: 리뷰는 review 패키지). 신고 처리는 ReportService 가 공통으로 한다. */
public interface ReportTarget {

	ReportTargetType type();

	/** 대상이 없거나 볼 수 없을 때 쓰는 오류(예: REVIEW_NOT_FOUND). */
	ErrorCode notFound();

	/** 숨김·해제와 신고 수 세기가 겹치지 않도록 대상 행을 잠그고 지금 상태를 읽는다. 행이 없으면 빈 값. */
	Optional<ReportedContent> lock(Long targetId);

	/** lock 으로 잠근 뒤에 부른다. 수정 시각은 그대로 둔다. */
	void hide(Long targetId);

	/** lock 으로 잠근 뒤에 부른다. 수정 시각은 그대로 둔다. */
	void unhide(Long targetId);

	/** 관리자 목록용. 없는 id 는 결과에서 빠진다. */
	Map<Long, ReportedContent> findAll(Collection<Long> targetIds);

}

package com.calledshot.menu;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.report.ReportTarget;
import com.calledshot.report.ReportTargetType;
import com.calledshot.report.ReportedContent;

/** 메뉴 신고. 작성자는 메뉴를 등록 신청한 회원(관리자가 직접 넣은 메뉴는 없음). */
@Component
@RequiredArgsConstructor
public class MenuReportTarget implements ReportTarget {

	private final MenuRepository menuRepository;

	@Override
	public ReportTargetType type() {
		return ReportTargetType.MENU;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.MENU_NOT_FOUND;
	}

	@Override
	public Optional<ReportedContent> lock(Long targetId) {
		return menuRepository.findByIdForUpdate(targetId).map(MenuReportTarget::toContent);
	}

	@Override
	public void hide(Long targetId) {
		menuRepository.setHidden(targetId, true);
	}

	@Override
	public void unhide(Long targetId) {
		menuRepository.setHidden(targetId, false);
	}

	@Override
	public Map<Long, ReportedContent> findAll(Collection<Long> targetIds) {
		return menuRepository.findAllById(targetIds).stream()
				.map(MenuReportTarget::toContent)
				.collect(Collectors.toMap(ReportedContent::id, Function.identity()));
	}

	private static ReportedContent toContent(Menu menu) {
		return new ReportedContent(menu.getId(), menu.getCreatedBy(), menu.getName(),
				!menu.isHidden() && !menu.isDeleted(), menu.isHidden(), menu.isDeleted());
	}

}

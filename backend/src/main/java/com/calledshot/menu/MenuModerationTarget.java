package com.calledshot.menu;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.moderation.ContentFilter;
import com.calledshot.moderation.ModeratedContent;
import com.calledshot.moderation.ModerationTarget;
import com.calledshot.moderation.ModerationTargetType;

/** 메뉴 신고·관리. 작성자는 메뉴를 등록 신청한 회원(관리자가 직접 넣은 메뉴는 없음). */
@Component
@RequiredArgsConstructor
public class MenuModerationTarget implements ModerationTarget {

	private final MenuRepository menuRepository;
	private final Clock clock;

	@Override
	public ModerationTargetType type() {
		return ModerationTargetType.MENU;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.MENU_NOT_FOUND;
	}

	@Override
	public Optional<ModeratedContent> lock(Long targetId) {
		return menuRepository.findByIdForUpdate(targetId).map(MenuModerationTarget::toContent);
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
	public void delete(Long targetId) {
		menuRepository.findById(targetId).orElseThrow().delete(LocalDateTime.now(clock));
	}

	@Override
	public Map<Long, ModeratedContent> findAll(Collection<Long> targetIds) {
		return menuRepository.findAllById(targetIds).stream()
				.map(MenuModerationTarget::toContent)
				.collect(Collectors.toMap(ModeratedContent::id, Function.identity()));
	}

	@Override
	public Page<ModeratedContent> list(ContentFilter filter, Pageable pageable) {
		Page<Menu> page = switch (filter) {
			case ALL -> menuRepository.findAll(pageable);
			case HIDDEN -> menuRepository.findByHiddenTrueAndDeletedAtIsNull(pageable);
			case DELETED -> menuRepository.findByDeletedAtIsNotNull(pageable);
		};
		return page.map(MenuModerationTarget::toContent);
	}

	private static ModeratedContent toContent(Menu menu) {
		boolean open = !menu.isHidden() && !menu.isDeleted();
		return new ModeratedContent(menu.getId(), menu.getCreatedBy(), menu.getName(), open, open, menu.isHidden(),
				menu.isDeleted(), menu.getCreatedAt());
	}

}

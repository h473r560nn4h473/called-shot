package com.calledshot.menu;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.report.PendingReports;
import com.calledshot.report.ReportStatus;
import com.calledshot.restaurant.Restaurant;

/** 가게 메뉴(승인된 메뉴)를 만들고 바꾼다. 회원은 직접 부르지 않고 메뉴 신청 승인·관리자 기능을 거친다. */
@Service
@RequiredArgsConstructor
public class MenuService {

	private final MenuRepository menuRepository;
	private final AdminActionLogger actionLogger;
	private final PendingReports pendingReports;
	private final Clock clock;

	/**
	 * 승인된 메뉴를 가게 메뉴에 반영한다. 같은 이름이 이미 있으면 새로 만들지 않고 가격만 바꾼다(가격을 안 적었으면 그대로).
	 * 그 메뉴가 숨겨져 있었으면 관리자가 다시 확인해 승인한 것이므로 다시 보이게 하고 처리 전 신고도 위반 아님으로 닫는다.
	 * 신고를 남겨 두면 다음 신고 한 건과 합쳐져 방금 승인한 메뉴가 다시 숨는다.
	 * 같은 새 메뉴가 동시에 승인되면 DB의 UNIQUE(가게·이름 키)가 하나만 받아 주고 늦은 쪽은 409가 된다.
	 */
	@Transactional
	public Menu applyApproved(Long adminId, Restaurant restaurant, String name, Integer price, Long submittedBy) {
		return menuRepository.findActiveByNameKeyForUpdate(restaurant.getId(), nameKey(name))
				.map(existing -> {
					if (price != null) {
						existing.changePrice(price);
					}
					if (existing.isHidden()) {
						existing.show();
						pendingReports.close(adminId, ModerationTargetType.MENU, existing.getId(),
								ReportStatus.REJECTED);
					}
					return existing;
				})
				.orElseGet(() -> saveUnique(Menu.register(restaurant, name, price, submittedBy)));
	}

	private Menu saveUnique(Menu menu) {
		try {
			return menuRepository.saveAndFlush(menu);
		}
		catch (DataIntegrityViolationException e) {
			throw new BusinessException(ErrorCode.DUPLICATE_MENU);
		}
	}

	/** 관리자의 메뉴 수정. 다른 메뉴와 이름이 겹치면 409. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public Menu update(Long adminId, Long menuId, String name, Integer price) {
		Menu menu = activeMenu(menuId);
		String normalized = MenuNames.normalize(name);
		menuRepository.findActiveByNameKey(menu.getRestaurant().getId(), nameKey(normalized))
				.filter(other -> !other.getId().equals(menuId))
				.ifPresent(other -> {
					throw new BusinessException(ErrorCode.DUPLICATE_MENU);
				});
		menu.update(normalized, price);
		actionLogger.log(adminId, AdminAction.UPDATE_MENU, AdminTargetType.MENU, menuId, null);
		return saveUnique(menu);
	}

	/** 관리자의 메뉴 삭제. 리뷰에 남은 메뉴 이름을 보여 줄 수 있게 행은 남기고 삭제 표시만 한다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long adminId, Long menuId) {
		activeMenu(menuId).delete(LocalDateTime.now(clock));
		actionLogger.log(adminId, AdminAction.DELETE, AdminTargetType.MENU, menuId, null);
	}

	/** 신고 숨김과 겹쳐도 숨김 표시를 덮어쓰지 않도록 행을 잠그고 최신 값을 읽는다. */
	private Menu activeMenu(Long menuId) {
		return menuRepository.findByIdForUpdate(menuId)
				.filter(menu -> !menu.isDeleted())
				.orElseThrow(() -> new BusinessException(ErrorCode.MENU_NOT_FOUND));
	}

	/** DB 생성 컬럼(menu.name_key)과 같은 규칙: 다듬은 이름에서 공백을 뺀다. 대소문자는 DB 비교에서 무시된다. */
	static String nameKey(String normalizedName) {
		return normalizedName.replace(" ", "");
	}

}

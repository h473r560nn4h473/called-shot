package com.calledshot.menu;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.restaurant.Restaurant;

/** 가게 메뉴(승인된 메뉴)를 만들고 바꾼다. 회원은 직접 부르지 않고 메뉴 신청 승인·관리자 기능을 거친다. */
@Service
@RequiredArgsConstructor
public class MenuService {

	private final MenuRepository menuRepository;

	/**
	 * 승인된 메뉴를 가게 메뉴에 반영한다. 같은 이름이 이미 있으면 새로 만들지 않고 가격만 바꾼다(가격을 안 적었으면 그대로).
	 * 같은 새 메뉴가 동시에 승인되면 DB의 UNIQUE(가게·이름 키)가 하나만 받아 주고 늦은 쪽은 409가 된다.
	 */
	@Transactional
	public Menu applyApproved(Restaurant restaurant, String name, Integer price, Long submittedBy) {
		return menuRepository.findActiveByNameKey(restaurant.getId(), nameKey(name))
				.map(existing -> {
					if (price != null) {
						existing.changePrice(price);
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

	/** DB 생성 컬럼(menu.name_key)과 같은 규칙: 다듬은 이름에서 공백을 뺀다. 대소문자는 DB 비교에서 무시된다. */
	static String nameKey(String normalizedName) {
		return normalizedName.replace(" ", "");
	}

}

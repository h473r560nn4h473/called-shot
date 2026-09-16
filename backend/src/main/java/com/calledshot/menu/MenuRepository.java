package com.calledshot.menu;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MenuRepository extends JpaRepository<Menu, Long> {

	List<Menu> findByRestaurantIdAndHiddenFalseAndDeletedAtIsNullOrderByIdAsc(Long restaurantId);

	/**
	 * 같은 이름(공백·대소문자 무시)의 삭제되지 않은 메뉴. nameKey 는 DB가 공백을 뺀 이름으로 채우고
	 * 비교는 컬럼의 콜레이션(utf8mb4_unicode_ci)이라 대소문자를 무시한다.
	 */
	@Query("SELECT m FROM Menu m WHERE m.restaurant.id = :restaurantId AND m.nameKey = :nameKey")
	Optional<Menu> findActiveByNameKey(Long restaurantId, String nameKey);

}

package com.calledshot.menu;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MenuRepository extends JpaRepository<Menu, Long> {

	/** [메뉴 id·가게 id] 쌍. 알림을 눌렀을 때 갈 가게를 찾는다. */
	@Query("SELECT m.id, m.restaurant.id FROM Menu m WHERE m.id IN :ids")
	List<Object[]> findRestaurantIdsByIdIn(Collection<Long> ids);

	List<Menu> findByRestaurantIdAndHiddenFalseAndDeletedAtIsNullOrderByIdAsc(Long restaurantId);

	/**
	 * 같은 이름(공백·대소문자 무시)의 삭제되지 않은 메뉴. nameKey 는 DB가 공백을 뺀 이름으로 채우고
	 * 비교는 컬럼의 콜레이션(utf8mb4_unicode_ci)이라 대소문자를 무시한다.
	 */
	@Query("SELECT m FROM Menu m WHERE m.restaurant.id = :restaurantId AND m.nameKey = :nameKey")
	Optional<Menu> findActiveByNameKey(Long restaurantId, String nameKey);

	/** findActiveByNameKey 와 같지만 행을 잠그고 최신 값을 읽는다(신고 숨김과 겹쳐도 덮어쓰지 않도록). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT m FROM Menu m WHERE m.restaurant.id = :restaurantId AND m.nameKey = :nameKey")
	Optional<Menu> findActiveByNameKeyForUpdate(Long restaurantId, String nameKey);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT m FROM Menu m WHERE m.id = :id")
	Optional<Menu> findByIdForUpdate(Long id);

	/** 숨김 표시만 바꾼다(수정 시각은 그대로). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Menu m SET m.hidden = :hidden WHERE m.id = :id")
	int setHidden(Long id, boolean hidden);

	/** 관리자 목록: 숨긴 것(지우지 않은 것만). */
	Page<Menu> findByHiddenTrueAndDeletedAtIsNull(Pageable pageable);

	/** 관리자 목록: 지운 것. */
	Page<Menu> findByDeletedAtIsNotNull(Pageable pageable);

}

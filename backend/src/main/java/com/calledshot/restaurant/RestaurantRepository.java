package com.calledshot.restaurant;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long>, JpaSpecificationExecutor<Restaurant> {

	/**
	 * 네모 안에서 이름에 검색어가 들어간 가게를 가까운 순으로 limit 개. 가까운 순은 경도 간격을 위도에 맞게 줄인
	 * 평면 거리로 어림한다. pattern 은 %·_ 를 걸러 낸 LIKE 패턴이다.
	 */
	@Query(value = """
			SELECT * FROM restaurant
			WHERE hidden = FALSE AND name LIKE :pattern
			  AND lat BETWEEN :minLat AND :maxLat AND lng BETWEEN :minLng AND :maxLng
			ORDER BY POW(lat - :lat, 2) + POW((lng - :lng) * :lngScale, 2), id
			LIMIT :limit
			""", nativeQuery = true)
	List<Restaurant> searchNearest(String pattern, BigDecimal minLat, BigDecimal maxLat, BigDecimal minLng,
			BigDecimal maxLng, double lat, double lng, double lngScale, int limit);

	/** 뽑기 후보는 id 와 좌표만 읽는다(반경이 넓으면 수천 곳이라 엔티티로 다 읽지 않는다). */
	@Query("""
			SELECT new com.calledshot.restaurant.RestaurantPoint(r.id, r.lat, r.lng) FROM Restaurant r
			WHERE r.hidden = false AND r.foodGroup IN :groups
			  AND r.lat BETWEEN :minLat AND :maxLat AND r.lng BETWEEN :minLng AND :maxLng
			""")
	List<RestaurantPoint> findPoints(Collection<FoodGroup> groups, BigDecimal minLat, BigDecimal maxLat,
			BigDecimal minLng, BigDecimal maxLng);

	/**
	 * 숨김 표시와 사유만 바꾼다. 엔티티 전체를 다시 쓰지 않으므로 그사이 다른 곳에서 바꾼 칸을 읽어 둔 옛 값으로
	 * 되돌리지 않는다.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Restaurant r SET r.hidden = :hidden, r.hiddenReason = :reason WHERE r.id = :id")
	int setHidden(Long id, boolean hidden, String reason);

	/** 가게 행을 잠그고 읽는다. 같은 가게에 대한 메뉴 신청 승인과 메뉴판 사진 내리기를 차례로 처리하는 데 쓴다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Restaurant r WHERE r.id = :id")
	Optional<Restaurant> findByIdForUpdate(Long id);

}

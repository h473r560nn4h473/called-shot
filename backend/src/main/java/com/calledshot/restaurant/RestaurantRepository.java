package com.calledshot.restaurant;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long>, JpaSpecificationExecutor<Restaurant> {

	/** 뽑기 후보는 id 와 좌표만 읽는다(반경이 넓으면 수천 곳이라 엔티티로 다 읽지 않는다). */
	@Query("""
			SELECT new com.calledshot.restaurant.RestaurantPoint(r.id, r.lat, r.lng) FROM Restaurant r
			WHERE r.hidden = false AND r.foodGroup IN :groups
			  AND r.lat BETWEEN :minLat AND :maxLat AND r.lng BETWEEN :minLng AND :maxLng
			""")
	List<RestaurantPoint> findPoints(Collection<FoodGroup> groups, BigDecimal minLat, BigDecimal maxLat,
			BigDecimal minLng, BigDecimal maxLng);

}

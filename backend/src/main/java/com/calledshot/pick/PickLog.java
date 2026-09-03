package com.calledshot.pick;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@Entity
@Table(name = "pick_log")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PickLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "restaurant_id", nullable = false)
	private Long restaurantId;

	@Column(name = "menu_id")
	private Long menuId;

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "radius_m", nullable = false)
	private int radiusM;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static PickLog of(Long restaurantId, Long menuId, Long userId, int radiusM) {
		PickLog log = new PickLog();
		log.restaurantId = restaurantId;
		log.menuId = menuId;
		log.userId = userId;
		log.radiusM = radiusM;
		return log;
	}

}

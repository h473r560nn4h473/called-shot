package com.calledshot.restaurant;

import java.math.BigDecimal;

import com.calledshot.global.geo.GeoPoint;

/** 뽑기 후보를 고를 때만 쓰는 가게 id 와 좌표. 후보 전체를 엔티티로 읽지 않으려고 따로 둔다. */
public record RestaurantPoint(Long id, BigDecimal lat, BigDecimal lng) {

	public GeoPoint point() {
		return new GeoPoint(lat.doubleValue(), lng.doubleValue());
	}

}

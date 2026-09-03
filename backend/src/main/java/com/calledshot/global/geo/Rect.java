package com.calledshot.global.geo;

/** 경도·위도 범위로 표현한 사각형 영역. */
public record Rect(double minLng, double minLat, double maxLng, double maxLat) {

	/** 중심에서 반경 radiusM 미터 원을 감싸는 사각형. 극지방에서도 값이 범위를 벗어나지 않게 자른다. */
	public static Rect around(GeoPoint center, int radiusM) {
		double dLat = Math.toDegrees(radiusM / GeoPoint.EARTH_RADIUS_M);
		double cosLat = Math.cos(Math.toRadians(center.lat()));
		double dLng = cosLat > 1e-9 ? Math.min(dLat / cosLat, 180) : 180;
		return new Rect(
				Math.max(center.lng() - dLng, -180),
				Math.max(center.lat() - dLat, -90),
				Math.min(center.lng() + dLng, 180),
				Math.min(center.lat() + dLat, 90));
	}

}

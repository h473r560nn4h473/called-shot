package com.calledshot.global.geo;

/** 위도·경도 좌표. 거리는 하버사인 공식으로 계산한다. */
public record GeoPoint(double lat, double lng) {

	public static final double EARTH_RADIUS_M = 6_371_000;

	public double distanceTo(GeoPoint other) {
		double dLat = Math.toRadians(other.lat - lat);
		double dLng = Math.toRadians(other.lng - lng);
		double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
				+ Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat))
				* Math.sin(dLng / 2) * Math.sin(dLng / 2);
		return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(a));
	}

	/** 소수 셋째 자리(약 100m 격자)로 반올림한 좌표. */
	public GeoPoint snapToGrid() {
		return new GeoPoint(Math.round(lat * 1000) / 1000.0, Math.round(lng * 1000) / 1000.0);
	}

}

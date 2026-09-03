package com.calledshot.global.geo;

/** 경도·위도 범위로 표현한 사각형 영역. */
public record Rect(double minLng, double minLat, double maxLng, double maxLat) {

	/**
	 * 중심에서 반경 radiusM 미터 원을 감싸는 사각형.
	 * 위도가 높을수록 경도 1도의 실제 거리가 짧아져 경도 폭이 커지므로 값이 유효 범위를 넘지 않게 자른다.
	 * 극점을 포함하거나 경도 ±180도를 넘는 원은 정확히 감싸지 못한다(국내 서비스라 해당 없음).
	 */
	public static Rect around(GeoPoint center, int radiusM) {
		double dLat = Math.toDegrees(radiusM / GeoPoint.EARTH_RADIUS_M);
		double dLng = Math.min(dLat / Math.cos(Math.toRadians(center.lat())), 180);
		return new Rect(
				Math.max(center.lng() - dLng, -180),
				Math.max(center.lat() - dLat, -90),
				Math.min(center.lng() + dLng, 180),
				Math.min(center.lat() + dLat, 90));
	}

}

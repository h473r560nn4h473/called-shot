package com.calledshot.global.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class GeoPointTest {

	private static final GeoPoint CITY_HALL = new GeoPoint(37.5663, 126.9779);

	@Test
	void distanceBetweenKnownPoints() {
		GeoPoint gwanghwamun = new GeoPoint(37.5759, 126.9769);

		assertThat(CITY_HALL.distanceTo(gwanghwamun)).isBetween(1060.0, 1080.0);
	}

	@Test
	void rectAroundCoversRadius() {
		Rect rect = Rect.around(CITY_HALL, 500);

		assertThat(CITY_HALL.distanceTo(new GeoPoint(rect.maxLat(), CITY_HALL.lng()))).isBetween(499.9, 510.0);
		assertThat(CITY_HALL.distanceTo(new GeoPoint(rect.minLat(), CITY_HALL.lng()))).isBetween(499.9, 510.0);
		assertThat(CITY_HALL.distanceTo(new GeoPoint(CITY_HALL.lat(), rect.maxLng()))).isBetween(499.9, 510.0);
		assertThat(CITY_HALL.distanceTo(new GeoPoint(CITY_HALL.lat(), rect.minLng()))).isBetween(499.9, 510.0);
	}

	@Test
	void rectNearPoleStaysFinite() {
		Rect rect = Rect.around(new GeoPoint(89.9999, 0), 2000);

		assertThat(rect.minLng()).isFinite().isGreaterThanOrEqualTo(-180);
		assertThat(rect.maxLng()).isFinite().isLessThanOrEqualTo(180);
		assertThat(rect.minLat()).isFinite().isGreaterThanOrEqualTo(-90);
		assertThat(rect.maxLat()).isFinite().isLessThanOrEqualTo(90);
	}

	@Test
	void snapToGridRoundsToThreeDecimals() {
		GeoPoint snapped = new GeoPoint(37.56634, 126.97794).snapToGrid();

		assertThat(snapped.lat()).isEqualTo(37.566, within(1e-9));
		assertThat(snapped.lng()).isEqualTo(126.978, within(1e-9));
	}

}

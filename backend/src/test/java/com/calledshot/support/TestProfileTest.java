package com.calledshot.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TestProfileTest extends IntegrationTest {

	@Test
	void testProfileHasNoSampleData() {
		Integer sampleCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM restaurant WHERE source_id LIKE 'sample-%'", Integer.class);

		assertThat(sampleCount).isZero();
	}

}

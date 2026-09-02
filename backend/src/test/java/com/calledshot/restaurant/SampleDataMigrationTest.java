package com.calledshot.restaurant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import com.calledshot.support.IntegrationTest;

/** 로컬 프로파일에서만 쓰는 샘플 데이터 SQL이 실제로 적용되는지 확인한다. */
@TestPropertySource(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/seed")
class SampleDataMigrationTest extends IntegrationTest {

	@Test
	void sampleRestaurantsAreLoaded() {
		List<String> names = jdbc.queryForList(
				"SELECT name FROM restaurant WHERE source = 'PUBLIC_DATA' AND source_id LIKE 'sample-%'", String.class);

		assertThat(names).hasSize(6).allMatch(name -> name.startsWith("샘플 "));
	}

	@Test
	void sampleBarIsInTheBarGroup() {
		String group = jdbc.queryForObject("SELECT food_group FROM restaurant WHERE source_id = 'sample-5'", String.class);

		assertThat(group).isEqualTo("BAR");
	}

	@Test
	void sampleMenusAreLoaded() {
		Integer menuCount = jdbc.queryForObject("""
				SELECT COUNT(*) FROM menu m JOIN restaurant r ON r.id = m.restaurant_id
				WHERE r.source_id LIKE 'sample-%' AND m.price IS NOT NULL
				""", Integer.class);

		assertThat(menuCount).isGreaterThanOrEqualTo(6);
	}

}

package com.calledshot.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/** 프로파일별 설정 파일이 서로의 역할을 침범하지 않는지 확인한다. */
class ProfileConfigTest {

	private PropertySource<?> load(String fileName) throws IOException {
		List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(fileName, new ClassPathResource(fileName));
		return sources.getFirst();
	}

	@Test
	void prodProfileReadsDatasourceFromEnvironment() throws IOException {
		PropertySource<?> prod = load("application-prod.yml");

		assertThat(prod.getProperty("spring.datasource.url")).hasToString("${DB_URL}");
		assertThat(prod.getProperty("spring.datasource.username")).hasToString("${DB_USERNAME}");
		assertThat(prod.getProperty("spring.datasource.password")).hasToString("${DB_PASSWORD}");
		assertThat(prod.getProperty("spring.flyway.locations")).isNull();
	}

	@Test
	void prodProfileHidesApiDocs() throws IOException {
		PropertySource<?> prod = load("application-prod.yml");

		assertThat(prod.getProperty("springdoc.api-docs.enabled")).isEqualTo(false);
		assertThat(prod.getProperty("springdoc.swagger-ui.enabled")).isEqualTo(false);
	}

	@Test
	void localProfileNeverPointsAtExternalDatabase() throws IOException {
		PropertySource<?> local = load("application-local.yml");

		assertThat(String.valueOf(local.getProperty("spring.datasource.url")))
				.contains("localhost")
				.doesNotContain("DB_URL");
		assertThat(String.valueOf(local.getProperty("spring.datasource.username"))).doesNotContain("DB_USERNAME");
		assertThat(String.valueOf(local.getProperty("spring.datasource.password"))).doesNotContain("DB_PASSWORD");
	}

}

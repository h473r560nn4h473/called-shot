package com.calledshot.restaurant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.calledshot.pick.ConvenienceMenus;

class FoodGroupMapperTest {

	@ParameterizedTest
	@CsvSource({
			"I2, I201, I20102, KOREAN",
			"I2, I202, I20201, CHINESE",
			"I2, I203, I20301, JAPANESE",
			"I2, I204, I20401, WESTERN",
			"I2, I205, I20501, WORLD",
			"I2, I206, I20601, WORLD",
			"I2, I210, I21003, FAST_FOOD",
			"I2, I210, I21004, FAST_FOOD",
			"I2, I210, I21005, FAST_FOOD",
			"I2, I210, I21006, FAST_FOOD",
			"I2, I210, I21007, SNACK",
			"I2, I210, I21099, SNACK",
			"I2, I210, I21001, CAFE",
			"I2, I210, I21002, CAFE",
			"I2, I210, I21008, CAFE",
			"I2, I212, I21201, CAFE",
			"I2, I207, I20701, CAFETERIA",
			"I2, I211, I21101, BAR",
			"G2, G204, G20405, CONVENIENCE"
	})
	void knownCodesMapToTheirGroup(String large, String middle, String small, FoodGroup expected) {
		FoodGroupMapper.Mapping mapping = FoodGroupMapper.of(large, middle, small).orElseThrow();

		assertThat(mapping.group()).isEqualTo(expected);
		assertThat(mapping.fallback()).isFalse();
	}

	@Test
	void unknownFoodCodeGoesToEtc() {
		FoodGroupMapper.Mapping mapping = FoodGroupMapper.of("I2", "I299", "I29999").orElseThrow();

		assertThat(mapping.group()).isEqualTo(FoodGroup.ETC);
		assertThat(mapping.fallback()).isTrue();
	}

	@Test
	void otherRetailIsNotAStore() {
		assertThat(FoodGroupMapper.of("G2", "G204", "G20404")).isEmpty();
	}

	@Test
	void convenienceMenusKeepTheirOrder() {
		assertThat(ConvenienceMenus.NAMES).containsExactly("도시락", "김밥", "삼각김밥", "샌드위치", "햄버거", "컵라면", "샐러드");
	}

}

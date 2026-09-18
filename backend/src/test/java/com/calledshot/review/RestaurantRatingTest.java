package com.calledshot.review;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.sql.Date;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

class RestaurantRatingTest extends IntegrationTest {

	private long restaurantId;
	private long userId;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		userId = signUp("me@calledshot.test", "별지기");
	}

	private void review(int rating, String status, boolean hidden, boolean deleted) {
		jdbc.update("""
				INSERT INTO review (restaurant_id, user_id, rating, content, visit_date, status, hidden, deleted_at,
				                    created_at, updated_at)
				VALUES (?, ?, ?, '내용', ?, ?, ?, IF(?, NOW(6), NULL), NOW(6), NOW(6))
				""", restaurantId, userId, rating, Date.valueOf(LocalDate.of(2026, 9, 1)), status, hidden, deleted);
	}

	private ResultActions detail() throws Exception {
		return mockMvc.perform(get("/api/restaurants/{id}", restaurantId));
	}

	@Test
	void averagesPublicReviewsOnly() throws Exception {
		review(5, "APPROVED", false, false);
		review(4, "APPROVED", false, false);
		review(1, "APPROVED", true, false);
		review(1, "APPROVED", false, true);
		review(1, "PENDING", false, false);
		review(1, "REJECTED", false, false);

		detail()
				.andExpect(jsonPath("$.rating.average").value(4.5))
				.andExpect(jsonPath("$.rating.count").value(2));
	}

	@Test
	void noReviewsGivesNullAverage() throws Exception {
		detail()
				.andExpect(jsonPath("$.rating.average").doesNotExist())
				.andExpect(jsonPath("$.rating.count").value(0));
	}

	@Test
	void roundsToOneDecimal() throws Exception {
		review(5, "APPROVED", false, false);
		review(4, "APPROVED", false, false);
		review(4, "APPROVED", false, false);

		// 13 / 3 = 4.333... → 4.3
		detail().andExpect(jsonPath("$.rating.average").value(4.3));
	}

}

package com.calledshot.vote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class VoteTest extends IntegrationTest {

	private long restaurantId;
	private String authorToken;
	private String voterToken;
	private long reviewId;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		authorToken = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "추천하는사람");
		voterToken = accessTokenFor("you@calledshot.test");
		reviewId = publicReview("맛있어요");
	}

	private long publicReview(String content) throws Exception {
		long id = writtenReview(authorToken, restaurantId, reviewJson(4, content, today(), "[]"));
		approveReview(id);
		return id;
	}

	private ResultActions vote(String token, long review, String type) throws Exception {
		return mockMvc.perform(post("/api/reviews/{id}/votes", review)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\": \"%s\"}".formatted(type)));
	}

	private ResultActions list(String query, String token) throws Exception {
		clearPersistenceContext();
		var request = get("/api/restaurants/{id}/reviews" + query, restaurantId);
		if (token != null) {
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
		}
		return mockMvc.perform(request);
	}

	@Test
	void sameVoteTwiceCancels() throws Exception {
		vote(voterToken, reviewId, "UP")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.upCount").value(1))
				.andExpect(jsonPath("$.downCount").value(0))
				.andExpect(jsonPath("$.myVote").value("UP"));

		vote(voterToken, reviewId, "UP")
				.andExpect(jsonPath("$.upCount").value(0))
				.andExpect(jsonPath("$.myVote").doesNotExist());
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vote", Integer.class)).isZero();
	}

	@Test
	void oppositeVoteSwitches() throws Exception {
		vote(voterToken, reviewId, "UP");

		vote(voterToken, reviewId, "DOWN")
				.andExpect(jsonPath("$.upCount").value(0))
				.andExpect(jsonPath("$.downCount").value(1))
				.andExpect(jsonPath("$.myVote").value("DOWN"));
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vote", Integer.class)).isEqualTo(1);
	}

	@Test
	void votingDoesNotMarkReviewAsEdited() throws Exception {
		// 리뷰의 수정 시각은 "작성자가 고쳤다"는 뜻이다. 남이 추천해도 바뀌면 안 된다.
		clearPersistenceContext();
		jdbc.update("UPDATE review SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", reviewId);

		vote(voterToken, reviewId, "UP").andExpect(status().isOk());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", String.class, reviewId))
				.startsWith("2026-01-01");
	}

	@Test
	void cannotVoteOwnReview() throws Exception {
		vote(authorToken, reviewId, "UP")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CANNOT_VOTE_OWN"));
	}

	@Test
	void unpublishedReviewIs404() throws Exception {
		long pending = writtenReview(authorToken, restaurantId, reviewJson(4, "대기", today(), "[]"));

		vote(voterToken, pending, "UP").andExpect(status().isNotFound());
	}

	@Test
	void invalidTypeIs400AndLoginRequired() throws Exception {
		vote(voterToken, reviewId, "LIKE").andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/reviews/{id}/votes", reviewId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"type\": \"UP\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void listShowsCountsAndMyVote() throws Exception {
		vote(voterToken, reviewId, "UP");

		list("", voterToken)
				.andExpect(jsonPath("$.content[0].upCount").value(1))
				.andExpect(jsonPath("$.content[0].myVote").value("UP"));
		list("", null)
				.andExpect(jsonPath("$.content[0].upCount").value(1))
				.andExpect(jsonPath("$.content[0].myVote").doesNotExist());
	}

	@Test
	void recommendedSortOrdersByScoreThenNewest() throws Exception {
		long liked = reviewId;
		long disliked = publicReview("별로");
		long plain = publicReview("보통");
		long newestPlain = publicReview("보통2");
		vote(voterToken, liked, "UP");
		vote(voterToken, disliked, "DOWN");

		String body = list("?sort=recommended", null).andReturn().getResponse().getContentAsString();
		List<Integer> ids = JsonPath.read(body, "$.content[*].id");

		assertThat(ids).containsExactly((int) liked, (int) newestPlain, (int) plain, (int) disliked);
	}

	@Test
	void unknownSortIs400() throws Exception {
		list("?sort=random", null).andExpect(status().isBadRequest());
	}

	@Test
	void reviewOfHiddenRestaurantIs404() throws Exception {
		jdbc.update("UPDATE restaurant SET hidden = TRUE WHERE id = ?", restaurantId);
		clearPersistenceContext();

		vote(voterToken, reviewId, "UP")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
	}

}

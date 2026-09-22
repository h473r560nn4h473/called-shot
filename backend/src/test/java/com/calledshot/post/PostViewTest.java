package com.calledshot.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class PostViewTest extends IntegrationTest {

	private String authorToken;
	private String viewerToken;
	private long postId;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		authorToken = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "읽는사람");
		viewerToken = accessTokenFor("you@calledshot.test");
		String body = mockMvc.perform(post("/api/posts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"조회수\", \"contentHtml\": \"<p>본문</p>\"}"))
				.andReturn().getResponse().getContentAsString();
		postId = ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private int view(MockHttpServletRequestBuilder request) throws Exception {
		clearPersistenceContext();
		String body = mockMvc.perform(request).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.viewCount");
	}

	private MockHttpServletRequestBuilder asMember(String token) {
		return get("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	private MockHttpServletRequestBuilder asGuest(String ip, String userAgent) {
		return get("/api/posts/{id}", postId).with(request -> {
			request.setRemoteAddr(ip);
			return request;
		}).header(HttpHeaders.USER_AGENT, userAgent);
	}

	@Test
	void firstViewCounts() throws Exception {
		assertThat(view(asMember(viewerToken))).isEqualTo(1);
	}

	@Test
	void sameMemberCountsOncePerDay() throws Exception {
		view(asMember(viewerToken));

		assertThat(view(asMember(viewerToken))).isEqualTo(1);
	}

	@Test
	void sameGuestCountsOncePerDay() throws Exception {
		view(asGuest("10.0.0.1", "Chrome"));

		assertThat(view(asGuest("10.0.0.1", "Chrome"))).isEqualTo(1);
	}

	@Test
	void differentViewersEachCount() throws Exception {
		view(asMember(viewerToken));
		view(asGuest("10.0.0.1", "Chrome"));
		view(asGuest("10.0.0.1", "Safari"));

		assertThat(view(asGuest("10.0.0.2", "Chrome"))).isEqualTo(4);
	}

	@Test
	void countsAgainAfterADay() throws Exception {
		view(asMember(viewerToken));
		clock.advance(Duration.ofHours(25));

		assertThat(view(asMember(viewerToken))).isEqualTo(2);
	}

	@Test
	void viewingDoesNotMarkPostAsEdited() throws Exception {
		clearPersistenceContext();
		jdbc.update("UPDATE post SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", postId);

		view(asMember(viewerToken));

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT updated_at FROM post WHERE id = ?", String.class, postId))
				.startsWith("2026-01-01");
	}

}

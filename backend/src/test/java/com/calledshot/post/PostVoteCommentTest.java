package com.calledshot.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class PostVoteCommentTest extends IntegrationTest {

	private String authorToken;
	private String readerToken;
	private long postId;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		authorToken = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "읽는사람");
		readerToken = accessTokenFor("you@calledshot.test");
		String body = mockMvc.perform(post("/api/posts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"추천해 주세요\", \"contentHtml\": \"<p>본문</p>\"}"))
				.andReturn().getResponse().getContentAsString();
		postId = ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private ResultActions vote(String token, String type) throws Exception {
		return mockMvc.perform(post("/api/posts/{id}/votes", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\": \"%s\"}".formatted(type)));
	}

	private ResultActions comment(String token, String content, Long parentId) throws Exception {
		return mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"%s\", \"parentId\": %s}".formatted(content, parentId)));
	}

	@Test
	void votesOnPost() throws Exception {
		vote(readerToken, "UP")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.upCount").value(1))
				.andExpect(jsonPath("$.myVote").value("UP"));
		vote(readerToken, "DOWN").andExpect(jsonPath("$.upCount").value(0)).andExpect(jsonPath("$.downCount").value(1));
	}

	@Test
	void cannotVoteOwnPost() throws Exception {
		vote(authorToken, "UP")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CANNOT_VOTE_OWN"));
	}

	@Test
	void commentsAndRepliesOnPostArePublic() throws Exception {
		String body = comment(readerToken, "좋은 글", null).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long root = ((Number) JsonPath.read(body, "$.id")).longValue();
		comment(authorToken, "고마워요", root).andExpect(status().isCreated());

		clearPersistenceContext();
		mockMvc.perform(get("/api/posts/{id}/comments", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].content").value("좋은 글"))
				.andExpect(jsonPath("$.content[0].replies[0].content").value("고마워요"));
	}

	@Test
	void listAndDetailShowCountsAndMyVote() throws Exception {
		vote(readerToken, "UP");
		comment(readerToken, "댓글", null);

		clearPersistenceContext();
		mockMvc.perform(get("/api/posts"))
				.andExpect(jsonPath("$.posts.content[0].upCount").value(1))
				.andExpect(jsonPath("$.posts.content[0].commentCount").value(1));
		clearPersistenceContext();
		mockMvc.perform(get("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
				.andExpect(jsonPath("$.myVote").value("UP"))
				.andExpect(jsonPath("$.commentCount").value(1));
	}

	@Test
	void deletedPostTakesNoVotesOrComments() throws Exception {
		mockMvc.perform(delete("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken));
		clearPersistenceContext();

		vote(readerToken, "UP").andExpect(status().isNotFound());
		comment(readerToken, "늦은 댓글", null).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/posts/{id}/comments", postId)).andExpect(status().isNotFound());
	}

	@Test
	void votingAndCommentingDoNotMarkPostAsEdited() throws Exception {
		clearPersistenceContext();
		jdbc.update("UPDATE post SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", postId);

		vote(readerToken, "UP");
		comment(readerToken, "댓글", null);

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT updated_at FROM post WHERE id = ?", String.class, postId))
				.startsWith("2026-01-01");
	}

}

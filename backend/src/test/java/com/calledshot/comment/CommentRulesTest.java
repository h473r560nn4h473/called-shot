package com.calledshot.comment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/** 공개되지 않은 글의 댓글은 고칠 수 없고 지워진 루트 댓글 아래에는 더 답할 수 없다. */
class CommentRulesTest extends IntegrationTest {

	private String authorToken;
	private String readerToken;
	private long postId;

	@BeforeEach
	void setUp() throws Exception {
		authorToken = tokenOf(insertUser("글쓴이"));
		readerToken = tokenOf(insertUser("읽는이"));
		postId = idOf(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"글\", \"contentHtml\": \"<p>본문</p>\"}")));
	}

	private static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private ResultActions comment(String token, String content, Long parentId) throws Exception {
		ResultActions result = mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"%s\", \"parentId\": %s}".formatted(content, parentId)));
		clearPersistenceContext();
		return result;
	}

	private ResultActions edit(String token, long commentId, String content) throws Exception {
		return mockMvc.perform(put("/api/comments/{id}", commentId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"%s\"}".formatted(content)));
	}

	@Test
	void commentOnHiddenPostCannotBeEdited() throws Exception {
		long commentId = idOf(comment(readerToken, "처음", null));
		jdbc.update("UPDATE post SET hidden = TRUE WHERE id = ?", postId);
		clearPersistenceContext();

		edit(readerToken, commentId, "고침")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
	}

	@Test
	void commentOnPublicPostCanBeEdited() throws Exception {
		long commentId = idOf(comment(readerToken, "처음", null));

		edit(readerToken, commentId, "고침").andExpect(status().isOk()).andExpect(jsonPath("$.content").value("고침"));
	}

	@Test
	void cannotReplyUnderDeletedRoot() throws Exception {
		long root = idOf(comment(authorToken, "루트", null));
		long reply = idOf(comment(readerToken, "답글", root));
		mockMvc.perform(delete("/api/comments/{id}", root).header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken))
				.andExpect(status().isNoContent());
		clearPersistenceContext();

		comment(authorToken, "답글의 답글", reply)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("COMMENT_NOT_FOUND"));
		comment(authorToken, "루트에 바로", root).andExpect(status().isNotFound());
	}

	@Test
	void rootTakesALimitedNumberOfReplies() throws Exception {
		long root = idOf(comment(readerToken, "루트", null));
		Long reader = jdbc.queryForObject("SELECT user_id FROM comment WHERE id = ?", Long.class, root);
		LocalDateTime now = LocalDateTime.now(clock);
		for (int i = 0; i < CommentService.MAX_REPLIES; i++) {
			jdbc.update("INSERT INTO comment (target_type, target_id, parent_id, user_id, content, created_at,"
					+ " updated_at) VALUES ('POST', ?, ?, ?, '답글', ?, ?)", postId, root, reader, now, now);
		}

		comment(authorToken, "하나 더", root)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TOO_MANY_REPLIES"));
	}

}

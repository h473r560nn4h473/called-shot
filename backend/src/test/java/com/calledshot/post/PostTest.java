package com.calledshot.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

class PostTest extends IntegrationTest {

	private String memberToken;
	private String otherToken;
	private String adminToken;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "다른사람");
		otherToken = accessTokenFor("you@calledshot.test");
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
	}

	private static String json(String type, String title, String html, boolean pinned) {
		return "{\"type\": \"%s\", \"title\": \"%s\", \"contentHtml\": \"%s\", \"pinned\": %s}"
				.formatted(type, title, html.replace("\"", "\\\""), pinned);
	}

	private ResultActions write(String token, String body) throws Exception {
		return mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	private long written(String token, String title, String html) throws Exception {
		String body = write(token, json("GENERAL", title, html, false)).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private ResultActions list(String query) throws Exception {
		clearPersistenceContext();
		return mockMvc.perform(get("/api/posts" + query));
	}

	private List<String> titles(String query) throws Exception {
		return JsonPath.read(list(query).andReturn().getResponse().getContentAsString(), "$.posts.content[*].title");
	}

	/** 검색어를 그대로(인코딩은 MockMvc 가) 보내 제목을 찾는다. */
	private List<String> searchTitles(String keyword) throws Exception {
		clearPersistenceContext();
		String body = mockMvc.perform(get("/api/posts").param("q", keyword).param("field", "title"))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.posts.content[*].title");
	}

	@Test
	void memberWritesGeneralPost() throws Exception {
		write(memberToken, json("GENERAL", "첫 글", "<p>안녕하세요</p>", false))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.type").value("GENERAL"))
				.andExpect(jsonPath("$.title").value("첫 글"))
				.andExpect(jsonPath("$.contentHtml").value("<p>안녕하세요</p>"))
				.andExpect(jsonPath("$.author.nickname").value("별지기"));
	}

	@Test
	void contentIsSanitizedOnSave() throws Exception {
		long id = written(memberToken, "공격", "<p>본문</p><script>alert(1)</script><img src=\"https://x.test/a.png\">");

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT content_html FROM post WHERE id = ?", String.class, id))
				.isEqualTo("<p>본문</p>");
	}

	@Test
	void onlyAdminsWriteOrPinNotices() throws Exception {
		write(memberToken, json("NOTICE", "공지", "<p>공지</p>", false)).andExpect(status().isForbidden());
		write(memberToken, json("GENERAL", "고정", "<p>고정</p>", true)).andExpect(status().isBadRequest());

		write(adminToken, json("NOTICE", "공지", "<p>공지</p>", true))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.pinned").value(true));
	}

	@Test
	void demotedAdminCannotEditNoticesOrWriteNewOnes() throws Exception {
		String body = write(adminToken, json("NOTICE", "공지", "<p>공지</p>", true)).andReturn().getResponse()
				.getContentAsString();
		long notice = ((Number) JsonPath.read(body, "$.id")).longValue();
		clearPersistenceContext();
		// 권한을 잃었지만 아직 예전(관리자) 토큰을 들고 있는 경우
		jdbc.update("UPDATE users SET role = 'USER' WHERE email = 'admin@calledshot.test'");

		mockMvc.perform(put("/api/posts/{id}", notice)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"바뀐 공지\", \"contentHtml\": \"<p>피싱 링크</p>\", \"pinned\": true}"))
				.andExpect(status().isForbidden());
		write(adminToken, json("NOTICE", "새 공지", "<p>공지</p>", false)).andExpect(status().isForbidden());
	}

	@Test
	void pinnedNoticesComeFirstAndPostsNewestFirst() throws Exception {
		written(memberToken, "첫째", "<p>1</p>");
		write(adminToken, json("NOTICE", "고정 공지", "<p>공지</p>", true));
		written(memberToken, "둘째", "<p>2</p>");

		list("")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.pinned[0].title").value("고정 공지"))
				.andExpect(jsonPath("$.posts.totalElements").value(2));
		assertThat(titles("")).containsExactly("둘째", "첫째");
		// 검색할 때는 고정 공지를 따로 올리지 않는다.
		list("?q=공지").andExpect(jsonPath("$.pinned").isEmpty());
	}

	@Test
	void searchByTitleContentAndAuthor() throws Exception {
		written(memberToken, "김치찌개 맛집", "<p>문래동</p>");
		written(otherToken, "국밥 후기", "<p>김치가 <strong>맛있음</strong></p>");

		assertThat(titles("?q=김치&field=title")).containsExactly("김치찌개 맛집");
		assertThat(titles("?q=김치&field=title_content")).containsExactly("국밥 후기", "김치찌개 맛집");
		assertThat(titles("?q=다른&field=author")).containsExactly("국밥 후기");
		// 태그 이름으로는 찾지 않는다.
		assertThat(titles("?q=strong&field=title_content")).isEmpty();
	}

	@Test
	void searchTreatsWildcardsLiterally() throws Exception {
		written(memberToken, "100% 맛집", "<p>a</p>");
		written(memberToken, "1000원 맛집", "<p>b</p>");
		written(memberToken, "a_b 메뉴", "<p>c</p>");
		written(memberToken, "axb 메뉴", "<p>d</p>");

		assertThat(searchTitles("100%")).containsExactly("100% 맛집");
		assertThat(searchTitles("a_b")).containsExactly("a_b 메뉴");
		assertThat(searchTitles("\\")).isEmpty();
	}

	@Test
	void hiddenAndDeletedPostsAreNotListed() throws Exception {
		long hidden = written(memberToken, "숨김", "<p>1</p>");
		long deleted = written(memberToken, "삭제", "<p>2</p>");
		written(memberToken, "공개", "<p>3</p>");
		clearPersistenceContext();
		jdbc.update("UPDATE post SET hidden = TRUE WHERE id = ?", hidden);
		mockMvc.perform(delete("/api/posts/{id}", deleted).header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isNoContent());

		assertThat(titles("")).containsExactly("공개");
		mockMvc.perform(get("/api/posts/{id}", deleted)).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/posts/{id}", hidden)).andExpect(status().isNotFound());
	}

	@Test
	void onlyAuthorEditsAndDeletes() throws Exception {
		long id = written(memberToken, "원래 제목", "<p>원래</p>");
		String edit = "{\"title\": \"고친 제목\", \"contentHtml\": \"<p>고침</p>\", \"pinned\": false}";

		mockMvc.perform(put("/api/posts/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
						.contentType(MediaType.APPLICATION_JSON).content(edit))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/posts/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/posts/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON).content(edit))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("고친 제목"))
				.andExpect(jsonPath("$.contentHtml").value("<p>고침</p>"));
	}

	@Test
	void detailIsPublic() throws Exception {
		long id = written(memberToken, "공개 글", "<p>누구나</p>");
		clearPersistenceContext();

		mockMvc.perform(get("/api/posts/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("공개 글"));
	}

	@Test
	void invalidInputIs400() throws Exception {
		write(memberToken, json("GENERAL", " ", "<p>본문</p>", false)).andExpect(status().isBadRequest());
		write(memberToken, json("GENERAL", "가".repeat(101), "<p>본문</p>", false)).andExpect(status().isBadRequest());
		// 걸러 내고 나면 아무것도 남지 않는 본문
		write(memberToken, json("GENERAL", "빈 글", "<script>alert(1)</script>", false))
				.andExpect(status().isBadRequest());
	}

	@Test
	void writingRequiresLogin() throws Exception {
		mockMvc.perform(post("/api/posts").contentType(MediaType.APPLICATION_JSON)
						.content(json("GENERAL", "익명", "<p>a</p>", false)))
				.andExpect(status().isUnauthorized());
	}

}

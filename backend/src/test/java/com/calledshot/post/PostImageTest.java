package com.calledshot.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class PostImageTest extends IntegrationTest {

	@Autowired
	PostImageCleaner cleaner;

	private String meToken;
	private String youToken;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		meToken = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "다른사람");
		youToken = accessTokenFor("you@calledshot.test");
	}

	private String upload(String token) throws Exception {
		String body = mockMvc.perform(multipart("/api/posts/images").file(TestImages.png(10, 10))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.url");
	}

	private static String html(String... imageUrls) {
		StringBuilder html = new StringBuilder("<p>본문</p>");
		for (String url : imageUrls) {
			html.append("<img src=\\\"").append(url).append("\\\">");
		}
		return html.toString();
	}

	private ResultActions write(String token, String html) throws Exception {
		return mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"사진 글\", \"contentHtml\": \"%s\"}".formatted(html)));
	}

	private long written(String token, String html) throws Exception {
		return ((Number) JsonPath.read(write(token, html).andReturn().getResponse().getContentAsString(), "$.id"))
				.longValue();
	}

	private Long targetOf(String url) {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT target_id FROM image WHERE CONCAT('/uploads/', stored_path) = ?", Long.class,
				url);
	}

	private int imageRows() {
		clearPersistenceContext();
		return jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'POST'", Integer.class);
	}

	@Test
	void uploadedImageWaitsUnattached() throws Exception {
		mockMvc.perform(multipart("/api/posts/images").file(TestImages.png(10, 10))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.url").value(startsWith("/uploads/post/")));

		assertThat(jdbc.queryForObject("SELECT target_id FROM image WHERE purpose = 'POST'", Long.class)).isNull();
	}

	@Test
	void listTellsWhichPostsHaveImages() throws Exception {
		written(meToken, html(upload(meToken)));
		written(meToken, html());

		mockMvc.perform(get("/api/posts"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.posts.content[0].hasImage").value(false))
				.andExpect(jsonPath("$.posts.content[1].hasImage").value(true));
	}

	@Test
	void savingPostAttachesImagesInContent() throws Exception {
		String url = upload(meToken);

		long id = written(meToken, html(url));

		assertThat(targetOf(url)).isEqualTo(id);
		assertThat(jdbc.queryForObject("SELECT content_html FROM post WHERE id = ?", String.class, id)).contains(url);
	}

	@Test
	void someoneElsesImageIsDroppedFromContent() throws Exception {
		String theirs = upload(youToken);

		long id = written(meToken, html(theirs));

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT content_html FROM post WHERE id = ?", String.class, id))
				.doesNotContain("<img");
		assertThat(targetOf(theirs)).isNull();
	}

	@Test
	void imageOfAnotherPostIsDroppedFromContent() throws Exception {
		String url = upload(meToken);
		long first = written(meToken, html(url));

		long second = written(meToken, html(url));

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT content_html FROM post WHERE id = ?", String.class, second))
				.doesNotContain("<img");
		assertThat(targetOf(url)).isEqualTo(first);
	}

	@Test
	void editingDeletesImagesNoLongerInContent() throws Exception {
		String kept = upload(meToken);
		String dropped = upload(meToken);
		long id = written(meToken, html(kept, dropped));

		mockMvc.perform(put("/api/posts/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"사진 글\", \"contentHtml\": \"%s\"}".formatted(html(kept))))
				.andExpect(status().isOk());

		assertThat(imageRows()).isEqualTo(1);
		assertThat(targetOf(kept)).isEqualTo(id);
	}

	@Test
	void deletingPostDeletesItsImages() throws Exception {
		long id = written(meToken, html(upload(meToken)));

		mockMvc.perform(delete("/api/posts/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken))
				.andExpect(status().isNoContent());

		assertThat(imageRows()).isZero();
	}

	@Test
	void moreThanTenImagesIs400() throws Exception {
		List<String> urls = new ArrayList<>();
		for (int i = 0; i < 11; i++) {
			urls.add(upload(meToken));
		}

		write(meToken, html(urls.toArray(String[]::new))).andExpect(status().isBadRequest());
	}

	@Test
	void cleanerDeletesOnlyOldUnattachedImages() throws Exception {
		String attached = upload(meToken);
		written(meToken, html(attached));
		upload(meToken);
		clearPersistenceContext();

		assertThat(cleaner.deleteUnattached(LocalDateTime.now(clock).plusHours(1))).isZero();
		assertThat(cleaner.deleteUnattached(LocalDateTime.now(clock).plusHours(25))).isEqualTo(1);
		assertThat(imageRows()).isEqualTo(1);
		assertThat(targetOf(attached)).isNotNull();
	}

	@Test
	void uploadTimeFollowsServiceClock() throws Exception {
		// 올린 시각과 정리 기준 시각이 같은 시계(서비스 시계)를 따라야 서버 시간대가 달라도 쓰는 중인 이미지를 지우지 않는다.
		clock.setInstant(Instant.now().minus(Duration.ofDays(10)));
		upload(meToken);

		assertThat(cleaner.deleteUnattached(LocalDateTime.now(clock).plusHours(23))).isZero();
		assertThat(cleaner.deleteUnattached(LocalDateTime.now(clock).plusHours(25))).isEqualTo(1);
	}

	@Test
	void unattachedUploadsAreLimitedPerDay() throws Exception {
		long me = jdbc.queryForObject("SELECT id FROM users WHERE email = 'me@calledshot.test'", Long.class);
		for (int i = 0; i < PostImages.MAX_UNATTACHED_PER_DAY; i++) {
			jdbc.update("INSERT INTO image (uploader_id, purpose, stored_path, content_type, size_bytes, width, height,"
					+ " created_at) VALUES (?, 'POST', CONCAT('post/limit-', UUID(), '.png'), 'image/png', 1, 1, 1, ?)",
					me, LocalDateTime.now(clock));
		}

		mockMvc.perform(multipart("/api/posts/images").file(TestImages.png(10, 10))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("TOO_MANY_UPLOADS"));
	}

	@Test
	void attachedUploadsAlsoCountTowardTheDailyLimit() throws Exception {
		long me = jdbc.queryForObject("SELECT id FROM users WHERE email = 'me@calledshot.test'", Long.class);
		for (int i = 0; i < PostImages.MAX_PER_DAY; i++) {
			jdbc.update("INSERT INTO image (uploader_id, purpose, target_id, stored_path, content_type, size_bytes,"
					+ " width, height, created_at)"
					+ " VALUES (?, 'POST', 1, CONCAT('post/limit-', UUID(), '.png'), 'image/png', 1, 1, 1, ?)",
					me, LocalDateTime.now(clock));
		}

		mockMvc.perform(multipart("/api/posts/images").file(TestImages.png(10, 10))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("TOO_MANY_UPLOADS"));
	}

	@Test
	void uploadRequiresLogin() throws Exception {
		mockMvc.perform(multipart("/api/posts/images").file(TestImages.png(10, 10)))
				.andExpect(status().isUnauthorized());
	}

}

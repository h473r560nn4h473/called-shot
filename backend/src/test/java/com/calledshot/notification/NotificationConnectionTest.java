package com.calledshot.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.concurrent.Executor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/**
 * DB 연결이 하나뿐일 때도 알림이 저장되는지 본다. 요청이 쥔 연결을 놓기 전에 알림 저장이 연결을 하나 더 기다리면
 * 요청이 풀 크기만큼 겹칠 때 서로 기다리다 멈춘다. 운영과 같이 다른 스레드에서 돌도록 실제 비동기 실행기를 쓴다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
		"spring.datasource.hikari.maximum-pool-size=1",
		"spring.datasource.hikari.connection-timeout=1000"})
class NotificationConnectionTest extends IntegrationTest {

	@TestBean(name = "taskExecutor")
	Executor taskExecutor;

	static Executor taskExecutor() {
		return new SimpleAsyncTaskExecutor();
	}

	@AfterEach
	void cleanUp() {
		truncateAllTables();
	}

	@Test
	void notificationIsSavedWithASingleConnection() throws Exception {
		String ownerToken = tokenOf(insertUser("별지기"));
		String aliceToken = tokenOf(insertUser("앨리스"));
		long postId = ((Number) JsonPath.read(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"추천해 주세요\", \"contentHtml\": \"<p>본문</p>\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(), "$.id")).longValue();

		mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"여기 어때요\", \"parentId\": null}"))
				.andExpect(status().isCreated());

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(
				jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class)).isEqualTo(1));
	}

}

package com.calledshot.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.report.dto.ReportRequest;
import com.calledshot.support.IntegrationTest;

/**
 * 서로 다른 다섯 명이 같은 댓글을 동시에 신고해도 숨김은 한 번만 일어나야 한다.
 * 두 번 일어나면 글의 댓글 수가 두 번 줄어든다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReportRaceTest extends IntegrationTest {

	@Autowired
	ReportService reportService;

	private final List<Long> userIds = new ArrayList<>();
	private long postId;
	private long commentId;

	@BeforeEach
	void setUp() {
		long authorId = insertUser("동시신고작성자");
		userIds.add(authorId);
		for (int i = 1; i <= 5; i++) {
			userIds.add(insertUser("동시신고" + i));
		}
		postId = insert("INSERT INTO post (user_id, type, title, content_html, content_text, comment_count,"
				+ " created_at, updated_at) VALUES (?, 'GENERAL', '글', '<p>본문</p>', '본문', 1, NOW(6), NOW(6))",
				authorId);
		commentId = insert("INSERT INTO comment (target_type, target_id, user_id, content, created_at, updated_at)"
				+ " VALUES ('POST', ?, ?, '댓글', NOW(6), NOW(6))", postId, authorId);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM report WHERE target_type = 'COMMENT' AND target_id = ?", commentId);
		jdbc.update("DELETE FROM comment WHERE id = ?", commentId);
		jdbc.update("DELETE FROM post WHERE id = ?", postId);
		userIds.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
		userIds.clear();
	}

	private long insert(String sql, Object... args) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
			for (int i = 0; i < args.length; i++) {
				statement.setObject(i + 1, args[i]);
			}
			return statement;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	@RepeatedTest(3)
	void simultaneousReportsHideOnce() throws Exception {
		ReportRequest request = new ReportRequest(ModerationTargetType.COMMENT, commentId, ReportReason.SPAM, null);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(5);
		List<Future<Object>> results = new ArrayList<>();
		for (Long reporterId : userIds.subList(1, 6)) {
			results.add(executor.submit(() -> {
				start.await();
				return reportService.report(reporterId, request);
			}));
		}
		start.countDown();
		for (Future<Object> result : results) {
			result.get();
		}
		executor.shutdown();

		assertThat(jdbc.queryForObject("SELECT hidden FROM comment WHERE id = ?", Boolean.class, commentId)).isTrue();
		assertThat(jdbc.queryForObject("SELECT comment_count FROM post WHERE id = ?", Integer.class, postId)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM report WHERE target_id = ? AND target_type = 'COMMENT'",
				Integer.class, commentId)).isEqualTo(5);
	}

}

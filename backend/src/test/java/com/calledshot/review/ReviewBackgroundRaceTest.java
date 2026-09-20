package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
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

import com.calledshot.comment.CommentService;
import com.calledshot.comment.CommentTargetType;
import com.calledshot.global.error.BusinessException;
import com.calledshot.review.dto.ReviewRequest;
import com.calledshot.support.IntegrationTest;

/**
 * 사용자 요청과 겹치는 다른 처리(영수증 정리 작업이나 같은 댓글을 두 번 지우는 요청)가 서로의 변경을 덮어쓰지 않아야 한다.
 * 사진 파일을 남기지 않도록 데이터는 DB에 직접 넣는다(영수증 이미지 행만 있고 파일은 없다).
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReviewBackgroundRaceTest extends IntegrationTest {

	@Autowired
	ReviewService reviewService;

	@Autowired
	ReviewReceiptCleaner cleaner;

	@Autowired
	CommentService commentService;

	private long restaurantId;
	private long authorId;
	private long reviewId;

	@BeforeEach
	void setUp() {
		restaurantId = insertRestaurant("race-bg", "배경작업식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		authorId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('배경경합', 'USER', 'ACTIVE', NOW(6), NOW(6))");
		long receipt = insert("INSERT INTO image (uploader_id, purpose, stored_path, content_type, size_bytes, width,"
				+ " height, created_at) VALUES (?, 'RECEIPT', CONCAT('receipt/race-', UUID(), '.png'), 'image/png', 1, 1, 1,"
				+ " NOW(6))", authorId);
		reviewId = insert("INSERT INTO review (restaurant_id, user_id, rating, content, visit_date, status,"
				+ " receipt_image_id, reject_reason, reviewed_at, created_at, updated_at)"
				+ " VALUES (?, ?, 3, '처음 내용', '2026-09-01', 'REJECTED', ?, '흐림', ?, NOW(6), NOW(6))",
				restaurantId, authorId, receipt, LocalDateTime.now(clock).minusDays(31));
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM comment WHERE target_type = 'REVIEW' AND target_id = ?", reviewId);
		jdbc.update("UPDATE review SET receipt_image_id = NULL WHERE id = ?", reviewId);
		jdbc.update("DELETE FROM image WHERE uploader_id = ?", authorId);
		jdbc.update("DELETE FROM review WHERE id = ?", reviewId);
		jdbc.update("DELETE FROM restaurant WHERE id = ?", restaurantId);
		jdbc.update("DELETE FROM users WHERE id = ?", authorId);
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

	private void race(Callable<?> first, Callable<?> second) throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		List<Future<Object>> results = List.of(executor.submit(() -> run(start, first)),
				executor.submit(() -> run(start, second)));
		start.countDown();
		for (Future<Object> result : results) {
			result.get();
		}
		executor.shutdown();
	}

	private static Object run(CountDownLatch start, Callable<?> task) throws Exception {
		start.await();
		try {
			return task.call();
		}
		catch (BusinessException e) {
			return e;
		}
	}

	@RepeatedTest(3)
	void cleanerRacingResubmissionNeverLosesIt() throws Exception {
		ReviewRequest resubmit = new ReviewRequest(4, "다시 낸 내용", LocalDate.of(2026, 9, 1), List.of(), List.of());

		race(() -> cleaner.deleteExpired(LocalDateTime.now(clock)),
				() -> reviewService.edit(authorId, reviewId, resubmit, null, null));

		String status = jdbc.queryForObject("SELECT status FROM review WHERE id = ?", String.class, reviewId);
		Long receipt = jdbc.queryForObject("SELECT receipt_image_id FROM review WHERE id = ?", Long.class, reviewId);
		if (status.equals("PENDING")) {
			// 재제출이 먼저: 내용이 바뀌고 다시 대기 중인 리뷰의 영수증은 정리 대상이 아니다.
			assertThat(jdbc.queryForObject("SELECT content FROM review WHERE id = ?", String.class, reviewId))
					.isEqualTo("다시 낸 내용");
			assertThat(receipt).isNotNull();
		}
		else {
			// 정리가 먼저: 영수증이 없어 재제출은 거절되고 리뷰는 그대로다.
			assertThat(status).isEqualTo("REJECTED");
			assertThat(receipt).isNull();
		}
	}

	@RepeatedTest(3)
	void deletingSameCommentTwiceCountsOnce() throws Exception {
		jdbc.update("UPDATE review SET status = 'APPROVED' WHERE id = ?", reviewId);
		commentService.write(CommentTargetType.REVIEW, reviewId, authorId, "하나", null);
		long second = commentService.write(CommentTargetType.REVIEW, reviewId, authorId, "둘",
				null).id();

		race(() -> {
			commentService.delete(authorId, second);
			return null;
		}, () -> {
			commentService.delete(authorId, second);
			return null;
		});

		assertThat(jdbc.queryForObject("SELECT comment_count FROM review WHERE id = ?", Integer.class, reviewId))
				.isEqualTo(1);
	}

}

package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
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

import com.calledshot.global.error.BusinessException;
import com.calledshot.review.dto.ReviewRequest;
import com.calledshot.support.IntegrationTest;

/**
 * 관리자가 승인하는 순간 작성자가 수정·삭제해도 한쪽 변경이 다른 쪽에 덮여 사라지거나 500이 나면 안 된다.
 * 사진 파일을 남기지 않도록 리뷰는 DB에 직접 넣는다(영수증 없이 대기 상태).
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReviewApprovalRaceTest extends IntegrationTest {

	@Autowired
	ReviewService reviewService;

	@Autowired
	ReviewApprovalService approvalService;

	private long restaurantId;
	private long authorId;
	private long adminId;
	private long reviewId;

	@BeforeEach
	void setUp() {
		restaurantId = insertRestaurant("race-review", "경합리뷰식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		authorId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('경합작성자', 'USER', 'ACTIVE', NOW(6), NOW(6))");
		adminId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('경합관리자', 'ADMIN', 'ACTIVE', NOW(6), NOW(6))");
		reviewId = insert("INSERT INTO review (restaurant_id, user_id, rating, content, visit_date, status,"
				+ " created_at, updated_at) VALUES (?, ?, 3, '처음 내용', '2026-09-01', 'PENDING', NOW(6), NOW(6))",
				restaurantId, authorId);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM review WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM restaurant WHERE id = ?", restaurantId);
		jdbc.update("DELETE FROM users WHERE id IN (?, ?)", authorId, adminId);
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
	void approvalRacingEditKeepsBothChanges() throws Exception {
		ReviewRequest edit = new ReviewRequest(4, "고친 내용", LocalDate.of(2026, 9, 1), List.of(), List.of());

		race(() -> reviewService.edit(authorId, reviewId, edit, null, null),
				() -> approvalService.approve(adminId, reviewId));

		// 둘 다 성공해야 한다(대기 중 수정과 승인은 서로 막을 이유가 없다). 어느 한쪽 변경도 덮여 사라지면 안 된다.
		assertThat(jdbc.queryForObject("SELECT content FROM review WHERE id = ?", String.class, reviewId))
				.isEqualTo("고친 내용");
		assertThat(jdbc.queryForObject("SELECT status FROM review WHERE id = ?", String.class, reviewId))
				.isEqualTo("APPROVED");
	}

	@RepeatedTest(3)
	void approvalRacingDeleteNeverResurrectsReview() throws Exception {
		race(() -> {
			reviewService.delete(authorId, reviewId);
			return null;
		}, () -> approvalService.approve(adminId, reviewId));

		// 삭제는 언제나 성공한다(승인 뒤 삭제도 정상). 승인 쪽이 삭제 표시를 덮어써 되살리면 안 된다.
		assertThat(jdbc.queryForObject("SELECT deleted_at FROM review WHERE id = ?", Object.class, reviewId)).isNotNull();
	}

}

package com.calledshot.menu.submission;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.support.IntegrationTest;

/**
 * 서로 다른 두 신청에 들어 있는 같은 새 메뉴가 동시에 승인돼도 메뉴는 하나만 생기고 늦은 쪽도 500이 되지 않아야 한다.
 * 사진 파일을 남기지 않도록 신청은 DB에 직접 넣는다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MenuApprovalConcurrencyTest extends IntegrationTest {

	@Autowired
	MenuSubmissionReviewService reviewService;

	private long restaurantId;
	private long userId;

	@BeforeEach
	void setUp() {
		restaurantId = insertRestaurant("race-place", "동시식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		userId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('동시승인', 'ADMIN', 'ACTIVE', NOW(6), NOW(6))");
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE i FROM menu_submission_item i JOIN menu_submission s ON s.id = i.submission_id"
				+ " WHERE s.restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM menu_submission WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM menu WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM restaurant WHERE id = ?", restaurantId);
		jdbc.update("DELETE FROM admin_action_log WHERE admin_id = ?", userId);
		jdbc.update("DELETE FROM notification WHERE recipient_id = ?", userId);
		jdbc.update("DELETE FROM users WHERE id = ?", userId);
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

	/** 메뉴 하나짜리 대기 신청. 돌려주는 값은 신청 id 와 항목 id 를 차례로 담은 배열. */
	private long[] pendingSubmission(String menuName) {
		long submissionId = insert("INSERT INTO menu_submission (restaurant_id, user_id, status, created_at, updated_at)"
				+ " VALUES (?, ?, 'PENDING', NOW(6), NOW(6))", restaurantId, userId);
		long itemId = insert("INSERT INTO menu_submission_item (submission_id, name, status, sort_order)"
				+ " VALUES (?, ?, 'PENDING', 0)", submissionId, menuName);
		return new long[] {submissionId, itemId};
	}

	@Test
	void sameNewMenuApprovedTwiceAtOnceCreatesOne() throws Exception {
		List<long[]> submissions = List.of(pendingSubmission("새메뉴"), pendingSubmission("새 메뉴"));

		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(submissions.size());
		List<Future<Boolean>> results = new ArrayList<>();
		for (long[] submission : submissions) {
			results.add(executor.submit(() -> {
				start.await();
				try {
					reviewService.review(userId, submission[0], List.of(submission[1]), null);
					return true;
				}
				catch (BusinessException e) {
					return false;
				}
			}));
		}
		start.countDown();
		for (Future<Boolean> result : results) {
			result.get();
		}
		executor.shutdown();

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu WHERE restaurant_id = ?", Integer.class, restaurantId))
				.isEqualTo(1);
	}

}

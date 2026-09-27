package com.calledshot.menu.submission;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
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
import com.calledshot.menu.submission.dto.MenuItemRequest;
import com.calledshot.support.IntegrationTest;

/**
 * 신청자가 수정·취소하는 순간 관리자가 같은 신청을 처리해도 둘 중 하나만 반영돼야 한다.
 * (승인됐는데 항목은 대기 상태로 바뀌거나 승인된 신청이 사진째 지워지거나 500이 나면 안 된다.)
 * 사진 파일을 남기지 않도록 신청은 DB에 직접 넣는다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MenuSubmissionRaceTest extends IntegrationTest {

	@Autowired
	MenuSubmissionService submissionService;

	@Autowired
	MenuSubmissionReviewService reviewService;

	private long restaurantId;
	private long memberId;
	private long submissionId;
	private long itemId;

	@BeforeEach
	void setUp() {
		restaurantId = insertRestaurant("race-submit", "경합식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		memberId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('경합신청자', 'USER', 'ACTIVE', NOW(6), NOW(6))");
		submissionId = insert("INSERT INTO menu_submission (restaurant_id, user_id, status, created_at, updated_at)"
				+ " VALUES (?, ?, 'PENDING', NOW(6), NOW(6))", restaurantId, memberId);
		itemId = insert("INSERT INTO menu_submission_item (submission_id, name, status, sort_order)"
				+ " VALUES (?, '김치찌개', 'PENDING', 0)", submissionId);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE i FROM menu_submission_item i JOIN menu_submission s ON s.id = i.submission_id"
				+ " WHERE s.restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM menu_submission WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM menu WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM restaurant WHERE id = ?", restaurantId);
		jdbc.update("DELETE FROM admin_action_log WHERE admin_id = ?", memberId);
		jdbc.update("DELETE FROM notification WHERE recipient_id = ?", memberId);
		jdbc.update("DELETE FROM users WHERE id = ?", memberId);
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

	/** 두 작업을 동시에 시작한다. BusinessException 은 정상적인 거절로 보고 그 밖의 예외는 테스트를 실패시킨다. */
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

	private String status() {
		return jdbc.queryForObject("SELECT status FROM menu_submission WHERE id = ?", String.class, submissionId);
	}

	@RepeatedTest(3)
	void editRacingApprovalLeavesConsistentState() throws Exception {
		race(() -> submissionService.replaceItems(memberId, submissionId, List.of(new MenuItemRequest("된장찌개", null))),
				() -> reviewService.review(memberId, submissionId, List.of(itemId), null));

		List<String> itemStatuses = jdbc.queryForList(
				"SELECT status FROM menu_submission_item WHERE submission_id = ?", String.class, submissionId);
		if (status().equals("APPROVED")) {
			// 승인이 먼저: 수정은 거절되고 항목은 승인 상태 그대로
			assertThat(itemStatuses).containsExactly("APPROVED");
		}
		else {
			// 수정이 먼저: 승인은 없던 항목이라 거절되고 신청은 대기 그대로
			assertThat(status()).isEqualTo("PENDING");
			assertThat(itemStatuses).containsExactly("PENDING");
		}
	}

	@RepeatedTest(3)
	void cancelRacingApprovalNeverDeletesApprovedSubmission() throws Exception {
		race(() -> {
			submissionService.cancel(memberId, submissionId);
			return null;
		}, () -> reviewService.review(memberId, submissionId, List.of(itemId), null));

		int remaining = jdbc.queryForObject("SELECT COUNT(*) FROM menu_submission WHERE id = ?", Integer.class,
				submissionId);
		int menus = jdbc.queryForObject("SELECT COUNT(*) FROM menu WHERE restaurant_id = ?", Integer.class,
				restaurantId);
		// 승인이 먼저면 신청과 메뉴가 남고 취소가 먼저면 둘 다 없다. 승인된 메뉴만 남고 신청이 사라지는 일은 없다.
		assertThat(remaining).isEqualTo(menus);
	}

}

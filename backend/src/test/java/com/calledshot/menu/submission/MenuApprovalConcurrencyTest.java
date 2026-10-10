package com.calledshot.menu.submission;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.calledshot.global.error.BusinessException;
import com.calledshot.support.IntegrationTest;

/**
 * 같은 가게의 메뉴 신청이 동시에 승인될 때 어느 쪽도 교착이나 충돌로 실패하지 않아야 한다.
 * 같은 새 메뉴가 두 신청에 들어 있어도 메뉴는 하나만 생기고 새 메뉴를 서로 다른 순서로 담았거나
 * 같은 옛 메뉴판 사진을 함께 정리하게 되어도 두 승인이 모두 끝난다. 관리자가 사진을 내리는 것과 승인이 겹쳐도 같다.
 * 사진 파일을 남기지 않도록 신청과 사진 행은 DB에 직접 넣는다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MenuApprovalConcurrencyTest extends IntegrationTest {

	@Autowired
	MenuSubmissionReviewService reviewService;

	@Autowired
	PlatformTransactionManager transactionManager;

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
		jdbc.update("DELETE FROM image WHERE uploader_id = ?", userId);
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
		return submission("PENDING", null, menuName);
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

	@Test
	void newMenusInOppositeOrderApprovedAtOnceBothSucceed() throws Exception {
		long[] first = submission("PENDING", null, "김치찌개", "된장찌개");
		long[] second = submission("PENDING", null, "된장찌개", "김치찌개");

		List<Throwable> failures = approveAllItemsAtOnce(first, second);

		assertThat(failures).isEmpty();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu WHERE restaurant_id = ?", Integer.class, restaurantId))
				.isEqualTo(2);
	}

	@Test
	void approvalsPruningTheSameOldPhotosAtOnceBothSucceed() throws Exception {
		for (int i = 0; i < 3; i++) {
			long[] old = submission("APPROVED", photo("old-" + i), "예전 메뉴 " + i);
			jdbc.update("UPDATE menu_submission SET reviewed_at = NOW(6) - INTERVAL ? DAY WHERE id = ?", 10 - i, old[0]);
		}
		long[] first = submission("PENDING", photo("new-1"), "새 메뉴 1");
		long[] second = submission("PENDING", photo("new-2"), "새 메뉴 2");

		List<Throwable> failures = approveAllItemsAtOnce(first, second);

		assertThat(failures).isEmpty();
		// 메뉴판 사진은 최신(공개)과 직전 두 장만 남는다.
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu_submission WHERE restaurant_id = ?"
				+ " AND status = 'APPROVED' AND image_id IS NOT NULL", Integer.class, restaurantId)).isEqualTo(2);
	}

	@Test
	void adminRemovingAPhotoWhileAnApprovalPrunesItBothSucceed() throws Exception {
		long[] oldest = submission("APPROVED", photo("oldest"), "예전 메뉴 1");
		long[] older = submission("APPROVED", photo("older"), "예전 메뉴 2");
		jdbc.update("UPDATE menu_submission SET reviewed_at = NOW(6) - INTERVAL 10 DAY WHERE id = ?", oldest[0]);
		jdbc.update("UPDATE menu_submission SET reviewed_at = NOW(6) - INTERVAL 9 DAY WHERE id = ?", older[0]);
		long oldestPhoto = jdbc.queryForObject("SELECT image_id FROM menu_submission WHERE id = ?", Long.class, oldest[0]);
		long[] fresh = submission("PENDING", photo("fresh"), "새 메뉴");

		// 새 승인은 가장 오래된 사진을 정리하고 관리자는 같은 사진을 내린다. 관리자 쪽은 금방 끝나서 겹치기 어려우므로
		// 사진을 내린 뒤 커밋을 잠깐 늦춰 그사이 승인이 시작되게 한다.
		TransactionTemplate adminTransaction = new TransactionTemplate(transactionManager);
		adminTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
		CountDownLatch photoRemoved = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		Future<?> removal = executor.submit(() -> adminTransaction.executeWithoutResult(status -> {
			reviewService.removePhoto(userId, oldest[0]);
			photoRemoved.countDown();
			sleepQuietly(1000);
		}));
		photoRemoved.await();
		Future<?> approval = executor.submit(() -> reviewService.review(userId, fresh[0], List.of(fresh[1]), null));
		List<Throwable> failures = new ArrayList<>();
		for (Future<?> result : List.of(removal, approval)) {
			try {
				result.get();
			}
			catch (ExecutionException e) {
				failures.add(e.getCause());
			}
		}
		executor.shutdown();

		assertThat(failures).isEmpty();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu WHERE restaurant_id = ?", Integer.class, restaurantId))
				.isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT image_id FROM menu_submission WHERE id = ?", Long.class, oldest[0]))
				.isNull();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE id = ?", Integer.class, oldestPhoto)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu_submission WHERE restaurant_id = ?"
				+ " AND status = 'APPROVED' AND image_id IS NOT NULL", Integer.class, restaurantId)).isEqualTo(2);
	}

	@Test
	void removingAnAlreadyRemovedPhotoDoesNothing() {
		long[] approved = submission("APPROVED", photo("once"), "예전 메뉴");

		reviewService.removePhoto(userId, approved[0]);
		reviewService.removePhoto(userId, approved[0]);

		assertThat(jdbc.queryForObject("SELECT image_id FROM menu_submission WHERE id = ?", Long.class, approved[0]))
				.isNull();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM admin_action_log WHERE admin_id = ?"
				+ " AND action = 'REMOVE_MENU_PHOTO'", Integer.class, userId)).isEqualTo(1);
	}

	/** 두 신청의 모든 메뉴를 동시에 승인하고 실패한 것의 예외를 모은다. */
	private List<Throwable> approveAllItemsAtOnce(long[]... submissions) throws Exception {
		List<Callable<?>> tasks = new ArrayList<>();
		for (long[] submission : submissions) {
			List<Long> itemIds = new ArrayList<>();
			for (int i = 1; i < submission.length; i++) {
				itemIds.add(submission[i]);
			}
			tasks.add(() -> reviewService.review(userId, submission[0], itemIds, null));
		}
		return runAtOnce(tasks.toArray(Callable<?>[]::new));
	}

	/** 작업들을 동시에 출발시키고 실패한 것의 예외를 모은다. */
	private List<Throwable> runAtOnce(Callable<?>... tasks) throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(tasks.length);
		List<Future<?>> results = new ArrayList<>();
		for (Callable<?> task : tasks) {
			results.add(executor.submit(() -> {
				start.await();
				return task.call();
			}));
		}
		start.countDown();
		List<Throwable> failures = new ArrayList<>();
		for (Future<?> result : results) {
			try {
				result.get();
			}
			catch (ExecutionException e) {
				failures.add(e.getCause());
			}
		}
		executor.shutdown();
		return failures;
	}

	private static void sleepQuietly(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** 메뉴판 사진 행(파일은 만들지 않는다). */
	private Long photo(String key) {
		return insert("INSERT INTO image (uploader_id, purpose, stored_path, content_type, size_bytes, width, height,"
				+ " created_at) VALUES (?, 'MENU_BOARD', ?, 'image/jpeg', 1, 1, 1, NOW(6))", userId,
				"menu/race-" + restaurantId + "-" + key + ".jpg");
	}

	/** 돌려주는 값은 신청 id 뒤에 항목 id들이 이어지는 배열. 승인된 신청은 처리 시각과 항목 상태도 승인으로 둔다. */
	private long[] submission(String status, Long imageId, String... menuNames) {
		boolean approved = "APPROVED".equals(status);
		long submissionId = insert("INSERT INTO menu_submission (restaurant_id, user_id, image_id, status, reviewed_at,"
				+ " created_at, updated_at) VALUES (?, ?, ?, ?, " + (approved ? "NOW(6)" : "NULL") + ", NOW(6), NOW(6))",
				restaurantId, userId, imageId, status);
		if (imageId != null) {
			jdbc.update("UPDATE image SET target_id = ? WHERE id = ?", submissionId, imageId);
		}
		long[] ids = new long[menuNames.length + 1];
		ids[0] = submissionId;
		for (int i = 0; i < menuNames.length; i++) {
			ids[i + 1] = insert("INSERT INTO menu_submission_item (submission_id, name, status, sort_order)"
					+ " VALUES (?, ?, ?, ?)", submissionId, menuNames[i], approved ? "APPROVED" : "PENDING", i);
		}
		return ids;
	}

}

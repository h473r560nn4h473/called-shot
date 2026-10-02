package com.calledshot.storereport;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.image.TestImages;
import com.calledshot.storereport.dto.StoreReportRequest;
import com.calledshot.support.IntegrationTest;

/**
 * 같은 회원의 제보가 동시에 들어와도 처리 전 한도(5개)와 가게당 하나 규칙을 지키는지. 실제로 커밋해야 서로의 저장을
 * 보므로 테스트 트랜잭션을 쓰지 않는다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StoreReportRaceTest extends IntegrationTest {

	@Autowired
	StoreReportService storeReportService;

	private long memberId;
	private long firstRestaurant;
	private long secondRestaurant;

	@BeforeEach
	void setUp() {
		memberId = insertUser("경합제보자");
		firstRestaurant = insertRestaurant("race-1", "첫 가게", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		secondRestaurant = insertRestaurant("race-2", "둘째 가게", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
	}

	@AfterEach
	void cleanUp() {
		truncateAllTables();
	}

	private Callable<Object> closure(long restaurantId) {
		return () -> storeReportService.submit(memberId,
				new StoreReportRequest(StoreReportType.CLOSURE, restaurantId, null, null, null, null),
				List.of(TestImages.png("evidence", 10, 10)));
	}

	/** 두 작업을 동시에 시작한다. BusinessException 은 정상적인 거절로 보고 그 밖의 예외는 테스트를 실패시킨다. */
	private void race(Callable<Object> first, Callable<Object> second) throws Exception {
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

	private static Object run(CountDownLatch start, Callable<Object> task) throws Exception {
		start.await();
		try {
			return task.call();
		}
		catch (BusinessException e) {
			return e;
		}
	}

	private int pending() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM store_report WHERE user_id = ? AND status = 'PENDING'",
				Integer.class, memberId);
	}

	@RepeatedTest(3)
	void sameRestaurantTwiceAtOnceLeavesOneReport() throws Exception {
		race(closure(firstRestaurant), closure(firstRestaurant));

		assertThat(pending()).isEqualTo(1);
	}

	@RepeatedTest(3)
	void limitHoldsWhenTheLastSlotIsTakenTwiceAtOnce() throws Exception {
		for (int i = 0; i < 4; i++) {
			jdbc.update("INSERT INTO store_report (user_id, type, name, food_group, address, status, created_at,"
					+ " updated_at) VALUES (?, 'NEW', ?, 'SNACK', '문래로 1', 'PENDING', NOW(6), NOW(6))", memberId,
					"새 가게 " + i);
		}

		race(closure(firstRestaurant), closure(secondRestaurant));

		assertThat(pending()).isEqualTo(5);
	}

}

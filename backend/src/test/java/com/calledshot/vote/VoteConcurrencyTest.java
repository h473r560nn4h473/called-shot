package com.calledshot.vote;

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

import com.calledshot.support.IntegrationTest;

/** 같은 사람이 버튼을 빠르게 여러 번 눌러도(동시 요청) 표는 하나 이하이고 리뷰의 추천 수는 실제 표 수와 같아야 한다. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class VoteConcurrencyTest extends IntegrationTest {

	private static final int CLICKS = 8;

	@Autowired
	VoteService voteService;

	private long restaurantId;
	private long authorId;
	private long voterId;
	private long reviewId;

	@BeforeEach
	void setUp() {
		restaurantId = insertRestaurant("race-vote", "추천식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		authorId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('추천받는사람', 'USER', 'ACTIVE', NOW(6), NOW(6))");
		voterId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('연타하는사람', 'USER', 'ACTIVE', NOW(6), NOW(6))");
		reviewId = insert("INSERT INTO review (restaurant_id, user_id, rating, content, visit_date, status,"
				+ " created_at, updated_at) VALUES (?, ?, 5, '맛있어요', '2026-09-01', 'APPROVED', NOW(6), NOW(6))",
				restaurantId, authorId);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM vote WHERE target_type = 'REVIEW' AND target_id = ?", reviewId);
		jdbc.update("DELETE FROM review WHERE id = ?", reviewId);
		jdbc.update("DELETE FROM restaurant WHERE id = ?", restaurantId);
		jdbc.update("DELETE FROM users WHERE id IN (?, ?)", authorId, voterId);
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

	@Test
	void rapidClicksKeepCountersMatchingVotes() throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(CLICKS);
		List<Future<?>> results = new ArrayList<>();
		for (int i = 0; i < CLICKS; i++) {
			VoteType type = i % 3 == 0 ? VoteType.DOWN : VoteType.UP;
			results.add(executor.submit(() -> {
				start.await();
				return voteService.vote(VoteTargetType.REVIEW, reviewId, voterId, type);
			}));
		}
		start.countDown();
		for (Future<?> result : results) {
			result.get();
		}
		executor.shutdown();

		int votes = jdbc.queryForObject("SELECT COUNT(*) FROM vote WHERE target_id = ?", Integer.class, reviewId);
		int ups = jdbc.queryForObject("SELECT COUNT(*) FROM vote WHERE target_id = ? AND value = 1", Integer.class,
				reviewId);
		int downs = votes - ups;
		assertThat(votes).isLessThanOrEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT up_count FROM review WHERE id = ?", Integer.class, reviewId)).isEqualTo(ups);
		assertThat(jdbc.queryForObject("SELECT down_count FROM review WHERE id = ?", Integer.class, reviewId))
				.isEqualTo(downs);
	}

}

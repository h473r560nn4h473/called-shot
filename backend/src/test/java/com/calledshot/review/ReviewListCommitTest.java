package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.support.IntegrationTest;

/**
 * 리뷰 목록을 실제 요청처럼 테스트 트랜잭션 밖에서 조회한다.
 * 다른 테스트는 테스트 트랜잭션 안에서 돌아 지연 로딩이 언제든 되므로 서비스 트랜잭션이 끝난 뒤 연관 데이터를 읽는 실수
 * (LazyInitializationException)가 드러나지 않는다. 또 한 페이지를 읽는 쿼리 수를 세어 N+1 이 생기지 않았는지 확인한다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReviewListCommitTest extends IntegrationTest {

	private static final int AUTHORS = 10;
	/** 가게 확인 1·리뷰 페이지(작성자·프로필·가게 함께) 1·전체 개수 1·먹은 메뉴 묶음 1 */
	private static final int MAX_QUERIES = 5;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	private long restaurantId;
	private final List<Long> userIds = new ArrayList<>();

	@BeforeEach
	void setUp() {
		restaurantId = insertRestaurant("commit-place", "커밋식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		long kimchi = insertMenu(restaurantId, "김치찌개", 9000);
		long jeyuk = insertMenu(restaurantId, "제육볶음", 10000);
		for (int i = 0; i < AUTHORS; i++) {
			long userId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
					+ " VALUES (?, 'USER', 'ACTIVE', NOW(6), NOW(6))", "커밋작성자" + i);
			userIds.add(userId);
			long reviewId = insert("INSERT INTO review (restaurant_id, user_id, rating, content, visit_date, status,"
					+ " created_at, updated_at) VALUES (?, ?, 4, '맛있어요', '2026-09-01', 'APPROVED', NOW(6), NOW(6))",
					restaurantId, userId);
			jdbc.update("INSERT INTO review_menu (review_id, menu_id) VALUES (?, ?), (?, ?)",
					reviewId, kimchi, reviewId, jeyuk);
		}
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE rm FROM review_menu rm JOIN review r ON r.id = rm.review_id WHERE r.restaurant_id = ?",
				restaurantId);
		jdbc.update("DELETE FROM review WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM menu WHERE restaurant_id = ?", restaurantId);
		jdbc.update("DELETE FROM restaurant WHERE id = ?", restaurantId);
		for (Long userId : userIds) {
			jdbc.update("DELETE FROM users WHERE id = ?", userId);
		}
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
	void pageOfReviewsLoadsOutsideTestTransactionInFewQueries() throws Exception {
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId).param("size", String.valueOf(AUTHORS)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(AUTHORS))
				.andExpect(jsonPath("$.content[0].author.nickname").isString())
				.andExpect(jsonPath("$.content[0].menus.length()").value(2));

		assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(MAX_QUERIES);
	}

}

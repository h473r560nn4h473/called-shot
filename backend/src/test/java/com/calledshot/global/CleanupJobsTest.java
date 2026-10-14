package com.calledshot.global;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.calledshot.auth.TokenCleanupJob;
import com.calledshot.notification.NotificationCleanupJob;
import com.calledshot.pick.PickLogCleanupJob;
import com.calledshot.support.IntegrationTest;
import com.calledshot.user.SuspensionLiftJob;

/** 매일·매시간 도는 정리 작업. 기준 시각 바로 전과 바로 뒤의 데이터로 경계를 확인한다. */
class CleanupJobsTest extends IntegrationTest {

	@Autowired
	NotificationCleanupJob notificationCleanupJob;

	@Autowired
	TokenCleanupJob tokenCleanupJob;

	@Autowired
	SuspensionLiftJob suspensionLiftJob;

	@Autowired
	PickLogCleanupJob pickLogCleanupJob;

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	@Test
	void deletesNotificationsOlderThan90Days() {
		long userId = insertUser("알림받는사람");
		String insert = "INSERT INTO notification (recipient_id, type, target_type, target_id, created_at)"
				+ " VALUES (?, 'COMMENT', 'POST', 1, ?)";
		jdbc.update(insert, userId, now().minusDays(90).minusMinutes(1));
		jdbc.update(insert, userId, now().minusDays(90).plusMinutes(1));

		notificationCleanupJob.run();

		assertThat(jdbc.queryForList("SELECT created_at FROM notification WHERE recipient_id = ?",
				LocalDateTime.class, userId)).hasSize(1).allMatch(createdAt -> createdAt.isAfter(now().minusDays(90)));
	}

	@Test
	void deletesPickLogsOlderThan180Days() {
		long restaurant = insertRestaurant("p-1", "별 국밥", "한식", 37.5, 127.0);
		String insert = "INSERT INTO pick_log (restaurant_id, radius_m, created_at) VALUES (?, 500, ?)";
		jdbc.update(insert, restaurant, now().minusDays(180).minusMinutes(1));
		jdbc.update(insert, restaurant, now().minusDays(180).plusMinutes(1));

		pickLogCleanupJob.run();

		assertThat(jdbc.queryForList("SELECT created_at FROM pick_log", LocalDateTime.class))
				.hasSize(1).allMatch(createdAt -> createdAt.isAfter(now().minusDays(180)));
	}

	@Test
	void deletesExpiredRefreshTokens() {
		long userId = insertUser("토큰주인");
		String insert = "INSERT INTO refresh_token (user_id, family_id, token_hash, expires_at, created_at)"
				+ " VALUES (?, ?, ?, ?, ?)";
		jdbc.update(insert, userId, UUID.randomUUID().toString(), "a".repeat(64), now().minusMinutes(1),
				now().minusDays(14));
		jdbc.update(insert, userId, UUID.randomUUID().toString(), "b".repeat(64), now().plusMinutes(1),
				now().minusDays(14));

		tokenCleanupJob.run();

		assertThat(jdbc.queryForList("SELECT token_hash FROM refresh_token WHERE user_id = ?", String.class, userId))
				.containsExactly("b".repeat(64));
	}

	@Test
	void deletesVerificationRecordsOlderThanOneDay() {
		String insert = "INSERT INTO email_verification (email, purpose, code_hash, expires_at, created_at)"
				+ " VALUES (?, 'SIGNUP', ?, ?, ?)";
		jdbc.update(insert, "old@calledshot.test", "c".repeat(64), now().minusDays(1), now().minusDays(1).minusMinutes(1));
		jdbc.update(insert, "recent@calledshot.test", "d".repeat(64), now().minusDays(1), now().minusDays(1).plusMinutes(1));

		tokenCleanupJob.run();

		assertThat(jdbc.queryForList("SELECT email FROM email_verification WHERE email LIKE '%@calledshot.test'",
				String.class)).containsExactly("recent@calledshot.test");
	}

	@Test
	void liftsSuspensionsWhoseTermHasEnded() {
		long ended = insertUser("정지끝");
		long ongoing = insertUser("정지중");
		long indefinite = insertUser("무기한");
		String suspend = "UPDATE users SET status = 'SUSPENDED', suspended_until = ? WHERE id = ?";
		jdbc.update(suspend, now().minusMinutes(1), ended);
		jdbc.update(suspend, now().plusMinutes(1), ongoing);
		jdbc.update(suspend, null, indefinite);

		suspensionLiftJob.run();

		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, ended))
				.isEqualTo("ACTIVE");
		assertThat(jdbc.queryForObject("SELECT suspended_until FROM users WHERE id = ?", LocalDateTime.class, ended))
				.isNull();
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, ongoing))
				.isEqualTo("SUSPENDED");
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, indefinite))
				.isEqualTo("SUSPENDED");
	}

}

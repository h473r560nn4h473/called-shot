package com.calledshot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.support.IntegrationTest;

class RefreshTokenServiceTest extends IntegrationTest {

	@Autowired
	RefreshTokenService refreshTokenService;

	private long userId;

	@BeforeEach
	void createUser() throws Exception {
		userId = signUp("me@calledshot.test", "별지기");
	}

	@Test
	void issueStoresOnlyHash() {
		String raw = refreshTokenService.issue(userId, "Chrome");
		clearPersistenceContext();

		Map<String, Object> row = jdbc.queryForMap("SELECT token_hash, device_info FROM refresh_token WHERE user_id = ?", userId);
		assertThat(raw).hasSize(43);
		assertThat((String) row.get("token_hash")).hasSize(64).isEqualTo(RefreshTokenService.hash(raw)).isNotEqualTo(raw);
		assertThat(row).containsEntry("device_info", "Chrome");
	}

	@Test
	void rotateIssuesNewTokenInSameFamily() {
		String first = refreshTokenService.issue(userId, "Chrome");

		RefreshTokenService.Rotation rotation = refreshTokenService.rotate(first);
		clearPersistenceContext();

		assertThat(rotation.userId()).isEqualTo(userId);
		assertThat(rotation.newRawToken()).isNotEqualTo(first);
		Integer families = jdbc.queryForObject(
				"SELECT COUNT(DISTINCT family_id) FROM refresh_token WHERE user_id = ?", Integer.class, userId);
		assertThat(families).isEqualTo(1);
		Object rotatedAt = jdbc.queryForObject("SELECT rotated_at FROM refresh_token WHERE token_hash = ?",
				Object.class, RefreshTokenService.hash(first));
		assertThat(rotatedAt).isNotNull();
	}

	@Test
	void expiredTokenIsRejected() {
		String raw = refreshTokenService.issue(userId, "Chrome");

		clock.advance(Duration.ofDays(15));

		assertThatThrownBy(() -> refreshTokenService.rotate(raw))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
	}

	@Test
	void unknownTokenIsRejected() {
		assertThatThrownBy(() -> refreshTokenService.rotate("no-such-token"))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
	}

	@Test
	void revokingOneDeviceKeepsTheOther() {
		String phone = refreshTokenService.issue(userId, "Phone");
		String laptop = refreshTokenService.issue(userId, "Laptop");

		refreshTokenService.revokeFamilyOf(phone);

		assertThatThrownBy(() -> refreshTokenService.rotate(phone)).isInstanceOf(BusinessException.class);
		assertThat(refreshTokenService.rotate(laptop).userId()).isEqualTo(userId);
	}

	@Test
	void revokeAllRemovesEveryDevice() {
		refreshTokenService.issue(userId, "Phone");
		refreshTokenService.issue(userId, "Laptop");

		refreshTokenService.revokeAll(userId);
		clearPersistenceContext();

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?", Integer.class, userId))
				.isZero();
	}

	@Test
	void reuseWithinGraceIsRejectedButKeepsFamily() {
		// 탭 두 개가 같은 토큰으로 거의 동시에 재발급을 요청하는 경우: 늦은 쪽만 실패하고 로그아웃되지는 않는다.
		String first = refreshTokenService.issue(userId, "Chrome");
		String second = refreshTokenService.rotate(first).newRawToken();

		assertThatThrownBy(() -> refreshTokenService.rotate(first)).isInstanceOf(BusinessException.class);

		assertThat(refreshTokenService.rotate(second).userId()).isEqualTo(userId);
	}

	@Test
	void reuseAfterGraceRevokesFamily() {
		String first = refreshTokenService.issue(userId, "Chrome");
		String second = refreshTokenService.rotate(first).newRawToken();
		clock.advance(Duration.ofSeconds(31));

		assertThatThrownBy(() -> refreshTokenService.rotate(first)).isInstanceOf(BusinessException.class);

		assertThatThrownBy(() -> refreshTokenService.rotate(second)).isInstanceOf(BusinessException.class);
	}

}

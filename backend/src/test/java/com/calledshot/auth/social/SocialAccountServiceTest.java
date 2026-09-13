package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.calledshot.support.IntegrationTest;
import com.calledshot.user.User;

class SocialAccountServiceTest extends IntegrationTest {

	private static final SocialProfile KAKAO_USER = new SocialProfile(SocialProvider.KAKAO, "4242");

	@Autowired
	SocialAccountService socialAccountService;

	@Test
	void tempNicknameUsesStarPrefix() {
		User user = socialAccountService.findOrRegister(KAKAO_USER);
		clearPersistenceContext();

		Map<String, Object> row = jdbc.queryForMap(
				"SELECT email, password_hash, nickname, role, status FROM users WHERE id = ?", user.getId());
		assertThat(row.get("email")).isNull();
		assertThat(row.get("password_hash")).isNull();
		assertThat((String) row.get("nickname")).matches("^별\\d{6}$");
		assertThat(row).containsEntry("role", "USER").containsEntry("status", "ACTIVE");
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM social_account WHERE user_id = ? AND provider = 'KAKAO' AND provider_user_id = '4242'",
				Integer.class, user.getId())).isEqualTo(1);
	}

	@Test
	void secondLoginReturnsSameUser() {
		User first = socialAccountService.findOrRegister(KAKAO_USER);
		User second = socialAccountService.findOrRegister(KAKAO_USER);

		assertThat(second.getId()).isEqualTo(first.getId());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
	}

	@Test
	void sameIdOnOtherProviderIsDifferentUser() {
		User kakao = socialAccountService.findOrRegister(KAKAO_USER);
		User naver = socialAccountService.findOrRegister(new SocialProfile(SocialProvider.NAVER, "4242"));

		assertThat(naver.getId()).isNotEqualTo(kakao.getId());
	}

	@Test
	void withdrawnUsersSocialLoginCreatesNewUser() {
		User first = socialAccountService.findOrRegister(KAKAO_USER);
		socialAccountService.unlinkAll(first.getId());
		first.withdraw(LocalDateTime.now(clock));
		clearPersistenceContext();

		User again = socialAccountService.findOrRegister(KAKAO_USER);

		assertThat(again.getId()).isNotEqualTo(first.getId());
	}

}

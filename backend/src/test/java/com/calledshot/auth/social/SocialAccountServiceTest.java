package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;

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
		User user = socialAccountService.findOrRegister(KAKAO_USER, null);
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
		User first = socialAccountService.findOrRegister(KAKAO_USER, null);
		User second = socialAccountService.findOrRegister(KAKAO_USER, null);

		assertThat(second.getId()).isEqualTo(first.getId());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
	}

	@Test
	void sameIdOnOtherProviderIsDifferentUser() {
		User kakao = socialAccountService.findOrRegister(KAKAO_USER, null);
		User naver = socialAccountService.findOrRegister(new SocialProfile(SocialProvider.NAVER, "4242"), null);

		assertThat(naver.getId()).isNotEqualTo(kakao.getId());
	}

	@Test
	void accountLeftOnWithdrawnUserStartsOver() {
		// 탈퇴와 연동이 동시에 일어나 탈퇴한 회원에 연결이 남은 경우에도 그 소셜 계정이 영영 못 쓰이게 되면 안 된다.
		User first = socialAccountService.findOrRegister(KAKAO_USER, null);
		jdbc.update("UPDATE users SET status = 'WITHDRAWN' WHERE id = ?", first.getId());
		clearPersistenceContext();

		User again = socialAccountService.findOrRegister(KAKAO_USER, null);
		clearPersistenceContext();

		assertThat(again.getId()).isNotEqualTo(first.getId());
		assertThat(jdbc.queryForObject("SELECT user_id FROM social_account", Long.class)).isEqualTo(again.getId());
	}

}

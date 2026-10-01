package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

import com.calledshot.support.IntegrationTest;

/**
 * 관리자는 설정의 관리자 명단(app.admin-emails)으로만 정해지고 이메일로만 로그인한다.
 * 테스트 명단: admin@calledshot.test 와 boss@calledshot.test
 */
class AdminAccountsTest extends IntegrationTest {

	@Autowired
	AdminAccountSync adminAccountSync;

	private String roleOf(long userId) {
		return jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, userId);
	}

	private long insertAccount(String email, String role, boolean verified) {
		long id = insertUser(email.substring(0, email.indexOf('@')));
		jdbc.update("UPDATE users SET email = ?, role = ?, email_verified_at = ? WHERE id = ?", email, role,
				verified ? java.sql.Timestamp.valueOf(java.time.LocalDateTime.now()) : null, id);
		return id;
	}

	@Test
	void everyListedEmailSignsUpAsAdmin() throws Exception {
		long boss = signUp("boss@calledshot.test", "사장");
		long member = signUp("me@calledshot.test", "별지기");

		assertThat(roleOf(boss)).isEqualTo("ADMIN");
		assertThat(roleOf(member)).isEqualTo("USER");
	}

	@Test
	void syncDemotesAdminsNotOnTheList() {
		long former = insertAccount("former@calledshot.test", "ADMIN", true);

		adminAccountSync.sync();
		clearPersistenceContext();

		assertThat(roleOf(former)).isEqualTo("USER");
	}

	@Test
	void syncPromotesVerifiedListedMemberAndUnlinksSocialAccounts() {
		long boss = insertAccount("boss@calledshot.test", "USER", true);
		jdbc.update("INSERT INTO social_account (user_id, provider, provider_user_id, created_at)"
				+ " VALUES (?, 'KAKAO', '4242', NOW(6))", boss);

		adminAccountSync.sync();
		clearPersistenceContext();

		assertThat(roleOf(boss)).isEqualTo("ADMIN");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_account WHERE user_id = ?", Integer.class, boss))
				.isZero();
	}

	@Test
	void syncPromotesEveryListedMemberEvenAfterAnotherAdmin() {
		long existingAdmin = insertAccount("admin@calledshot.test", "ADMIN", true);
		long boss = insertAccount("boss@calledshot.test", "USER", true);

		adminAccountSync.sync();
		clearPersistenceContext();

		assertThat(roleOf(existingAdmin)).isEqualTo("ADMIN");
		assertThat(roleOf(boss)).isEqualTo("ADMIN");
	}

	@Test
	void demotedAdminTokenLosesAdminAccess() throws Exception {
		signUp("admin@calledshot.test", "관리자");
		String token = accessTokenFor("admin@calledshot.test");
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk());

		// 명단에서 빠진 뒤 다시 시작한 상황: DB 권한이 바뀌고 상태 캐시는 비어 있다
		jdbc.update("UPDATE users SET role = 'USER' WHERE email = 'admin@calledshot.test'");
		clearPersistenceContext();
		userAccessCache.clear();

		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	@Test
	void syncNeedsVerifiedEmail() {
		long unverified = insertAccount("boss@calledshot.test", "USER", false);
		long unverifiedAdmin = insertAccount("admin@calledshot.test", "ADMIN", false);

		adminAccountSync.sync();
		clearPersistenceContext();

		assertThat(roleOf(unverified)).isEqualTo("USER");
		assertThat(roleOf(unverifiedAdmin)).isEqualTo("USER");
	}

	@Test
	void adminCannotLinkSocialAccount() throws Exception {
		signUp("admin@calledshot.test", "관리자");

		mockMvc.perform(post("/api/users/me/social-accounts/kakao/link")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenFor("admin@calledshot.test")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_SOCIAL_NOT_ALLOWED"));
	}

	@Test
	void adminCannotLogInWithSocialAccount() throws Exception {
		socialLogin("kakao", "4242");
		jdbc.update("UPDATE users SET role = 'ADMIN'");
		clearPersistenceContext();

		MockHttpServletResponse response = socialLogin("kakao", "4242");

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=admin");
	}

}

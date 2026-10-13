package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.calledshot.support.IntegrationTest;

/** 서버에서 실행하는 관리자 명령. 비밀번호는 터미널 대신 미리 정한 입력으로 넣는다. */
class AdminCommandTest extends IntegrationTest {

	@Autowired
	AdminCommand adminCommand;

	private final ByteArrayOutputStream output = new ByteArrayOutputStream();

	private int run(PasswordPrompt prompt, String... args) {
		return adminCommand.run(List.of(args), prompt, new PrintStream(output, true, StandardCharsets.UTF_8));
	}

	private String printed() {
		return output.toString(StandardCharsets.UTF_8);
	}

	/** 정해 둔 입력을 차례로 돌려주는 가짜 입력. */
	private static PasswordPrompt typed(String... inputs) {
		Deque<String> queue = new ArrayDeque<>(Arrays.asList(inputs));
		return label -> Optional.ofNullable(queue.poll()).map(String::toCharArray);
	}

	private Optional<String> column(String column, String email) {
		clearPersistenceContext();
		return jdbc.queryForList("SELECT " + column + " FROM users WHERE email = ?", String.class, email).stream().findFirst();
	}

	@Test
	void createsVerifiedAdminWithFirstGreekLetter() throws Exception {
		int code = run(typed("password1", "password1"), "create", " Admin@CalledShot.test ");

		assertThat(code).isZero();
		assertThat(column("role", "admin@calledshot.test")).contains("ADMIN");
		assertThat(column("nickname", "admin@calledshot.test")).contains("조율자 α");
		assertThat(column("email_verified_at", "admin@calledshot.test")).isPresent();
		login("admin@calledshot.test", "password1").andExpect(status().isOk());
	}

	@Test
	void secondAdminGetsBeta() {
		run(typed("password1", "password1"), "create", "admin@calledshot.test");
		run(typed("password2", "password2"), "create", "boss@calledshot.test");

		assertThat(column("nickname", "boss@calledshot.test")).contains("조율자 β");
	}

	@Test
	void rejectsDuplicateEmail() throws Exception {
		signUp("taken@calledshot.test", "별지기");

		int code = run(typed("password1", "password1"), "create", "taken@calledshot.test");

		assertThat(code).isEqualTo(1);
		assertThat(column("role", "taken@calledshot.test")).contains("USER");
	}

	@Test
	void rejectsMismatchedOrWeakPassword() {
		assertThat(run(typed("password1", "password2"), "create", "admin@calledshot.test")).isEqualTo(1);
		assertThat(run(typed("short1", "short1"), "create", "admin@calledshot.test")).isEqualTo(1);
		assertThat(column("role", "admin@calledshot.test")).isEmpty();
	}

	@Test
	void failsWithoutTerminal() {
		int code = run(label -> Optional.empty(), "create", "admin@calledshot.test");

		assertThat(code).isEqualTo(1);
		assertThat(printed()).contains("터미널");
		assertThat(column("role", "admin@calledshot.test")).isEmpty();
	}

	@Test
	void rejectsUnknownCommandAndMissingEmail() {
		assertThat(run(typed(), "promote", "a@calledshot.test")).isEqualTo(1);
		assertThat(run(typed(), "create")).isEqualTo(1);
		assertThat(printed()).contains("create");
	}

	@Test
	void passwordChangesLoginAndRevokesTokens() throws Exception {
		run(typed("password1", "password1"), "create", "admin@calledshot.test");
		login("admin@calledshot.test", "password1").andExpect(status().isOk());

		int code = run(typed("password9", "password9"), "password", "admin@calledshot.test");

		assertThat(code).isZero();
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token", Integer.class)).isZero();
		login("admin@calledshot.test", "password1").andExpect(status().isUnauthorized());
		login("admin@calledshot.test", "password9").andExpect(status().isOk());
	}

	@Test
	void passwordRefusesMembers() throws Exception {
		signUp("member@calledshot.test", "별지기");

		assertThat(run(typed("password9", "password9"), "password", "member@calledshot.test")).isEqualTo(1);
	}

	@Test
	void removeKeepsNicknameAndBlocksLogin() throws Exception {
		run(typed("password1", "password1"), "create", "admin@calledshot.test");
		long id = jdbc.queryForObject("SELECT id FROM users WHERE email = 'admin@calledshot.test'", Long.class);

		int code = run(typed(), "remove", "admin@calledshot.test");

		assertThat(code).isZero();
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT nickname FROM users WHERE id = ?", String.class, id)).isEqualTo("조율자 α");
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id)).isEqualTo("WITHDRAWN");
		login("admin@calledshot.test", "password1").andExpect(status().isUnauthorized());

		// 뺀 관리자의 글자는 다시 쓰지 않는다
		run(typed("password1", "password1"), "create", "admin@calledshot.test");
		assertThat(column("nickname", "admin@calledshot.test")).contains("조율자 β");
	}

	@Test
	void listShowsAdminsWithoutPasswords() {
		run(typed("password1", "password1"), "create", "admin@calledshot.test");
		output.reset();

		assertThat(run(typed(), "list")).isZero();
		assertThat(printed()).contains("admin@calledshot.test", "조율자 α", "ACTIVE").doesNotContain("$2");
	}

	@Test
	void nextLetterIsTheFirstUnused() {
		assertThat(AdminCommand.nextNickname(java.util.Set.of())).contains("조율자 α");
		assertThat(AdminCommand.nextNickname(java.util.Set.of("조율자 α", "조율자 γ"))).contains("조율자 β");
		java.util.Set<String> all = AdminCommand.LETTERS.chars().mapToObj(c -> "조율자 " + (char) c)
				.collect(java.util.stream.Collectors.toSet());
		assertThat(AdminCommand.nextNickname(all)).isEmpty();
	}

}

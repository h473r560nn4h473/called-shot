package com.calledshot.user;

import java.io.PrintStream;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.auth.RefreshTokenService;
import com.calledshot.user.dto.SignupRequest;

/**
 * 관리자 계정은 웹이 아니라 서버에서 이 명령으로만 만들거나 비밀번호를 바꾸거나 뺀다.
 * 관리자 계정 하나를 빼앗겨도 그 계정으로 다른 관리자를 만들거나 관리자 계정을 바꿀 수 없게 하기 위해서다.
 */
@Component
@RequiredArgsConstructor
public class AdminCommand {

	static final String NICKNAME_PREFIX = "조율자 ";
	/** 별 이름(바이어 명명법)처럼 그리스 소문자를 차례로 붙인다. */
	static final String LETTERS = "αβγδεζηθικλμνξοπρστυφχψω";
	private static final Pattern PASSWORD = Pattern.compile(SignupRequest.PASSWORD_REGEX);
	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
	private static final String USAGE = "쓰는 법: admin create|password|remove <전자우편>, admin list";

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenService refreshTokenService;
	private final UserAccessCache userAccessCache;
	private final Clock clock;

	/** 성공하면 0이고 아니면 1. */
	@Transactional
	public int run(List<String> args, PasswordPrompt prompt, PrintStream out) {
		String command = args.isEmpty() ? "" : args.get(0);
		if (command.equals("list")) {
			return list(out);
		}
		if (args.size() != 2 || !Set.of("create", "password", "remove").contains(command)) {
			out.println(USAGE);
			return 1;
		}
		String email = UserService.normalizeEmail(args.get(1));
		if (!EMAIL.matcher(email).matches()) {
			out.println("전자우편 형식이 아닙니다: " + email);
			return 1;
		}
		return switch (command) {
			case "create" -> create(email, prompt, out);
			case "password" -> changePassword(email, prompt, out);
			default -> remove(email, out);
		};
	}

	private int create(String email, PasswordPrompt prompt, PrintStream out) {
		if (userRepository.existsByEmail(email)) {
			out.println("이미 쓰는 전자우편입니다: " + email);
			return 1;
		}
		Set<String> used = userRepository.findByRole(Role.ADMIN).stream().map(User::getNickname).collect(Collectors.toSet());
		Optional<String> nickname = nextNickname(used);
		if (nickname.isEmpty()) {
			out.println("붙일 그리스 문자를 모두 썼습니다.");
			return 1;
		}
		Optional<String> password = newPassword(prompt, out);
		if (password.isEmpty()) {
			return 1;
		}
		LocalDateTime now = LocalDateTime.now(clock);
		userRepository.save(User.signUp(email, now, passwordEncoder.encode(password.get()), nickname.get(), Role.ADMIN));
		out.println("관리자를 만들었습니다: " + email + " (" + nickname.get() + ")");
		return 0;
	}

	private int changePassword(String email, PasswordPrompt prompt, PrintStream out) {
		Optional<User> admin = activeAdmin(email, out);
		if (admin.isEmpty()) {
			return 1;
		}
		Optional<String> password = newPassword(prompt, out);
		if (password.isEmpty()) {
			return 1;
		}
		admin.get().changePassword(passwordEncoder.encode(password.get()));
		signOutEverywhere(admin.get());
		out.println("비밀번호를 바꾸고 모든 기기에서 소등시켰습니다: " + email);
		return 0;
	}

	private int remove(String email, PrintStream out) {
		Optional<User> admin = activeAdmin(email, out);
		if (admin.isEmpty()) {
			return 1;
		}
		admin.get().retireAdmin(LocalDateTime.now(clock));
		signOutEverywhere(admin.get());
		out.println("관리자를 뺐습니다: " + email + " (" + admin.get().getNickname() + ", 이 글자는 다시 쓰지 않습니다)");
		return 0;
	}

	private int list(PrintStream out) {
		List<User> admins = userRepository.findByRole(Role.ADMIN).stream().sorted(Comparator.comparing(User::getId)).toList();
		if (admins.isEmpty()) {
			out.println("관리자가 없습니다.");
		}
		admins.forEach(admin -> out.println(
				(admin.getEmail() == null ? "-" : admin.getEmail()) + "\t" + admin.getNickname() + "\t" + admin.getStatus()));
		return 0;
	}

	/** 뺀 관리자의 글자도 쓰인 것으로 본다(그 이름으로 쓴 공지가 남아 있으므로). */
	static Optional<String> nextNickname(Set<String> used) {
		return LETTERS.chars().mapToObj(letter -> NICKNAME_PREFIX + (char) letter)
				.filter(nickname -> !used.contains(nickname))
				.findFirst();
	}

	private Optional<User> activeAdmin(String email, PrintStream out) {
		Optional<User> admin = userRepository.findByEmail(email)
				.filter(user -> user.getRole() == Role.ADMIN && user.getStatus() != UserStatus.WITHDRAWN);
		if (admin.isEmpty()) {
			out.println("관리자 계정이 아닙니다: " + email);
		}
		return admin;
	}

	private Optional<String> newPassword(PasswordPrompt prompt, PrintStream out) {
		Optional<char[]> first = prompt.read("새 비밀번호");
		Optional<char[]> second = first.isEmpty() ? Optional.empty() : prompt.read("새 비밀번호 확인");
		try {
			if (first.isEmpty() || second.isEmpty()) {
				out.println("비밀번호를 받을 터미널이 없습니다. -T 없이 실행해 주세요.");
				return Optional.empty();
			}
			if (!Arrays.equals(first.get(), second.get())) {
				out.println("두 비밀번호가 다릅니다.");
				return Optional.empty();
			}
			String password = new String(first.get());
			if (!PASSWORD.matcher(password).matches()) {
				out.println("비밀번호는 공백을 제외한 영문·숫자·특수문자 8~64자이며 영문과 숫자를 모두 포함해야 합니다.");
				return Optional.empty();
			}
			return Optional.of(password);
		}
		finally {
			first.ifPresent(chars -> Arrays.fill(chars, '\0'));
			second.ifPresent(chars -> Arrays.fill(chars, '\0'));
		}
	}

	private void signOutEverywhere(User admin) {
		refreshTokenService.revokeAll(admin.getId());
		userAccessCache.evict(admin.getId());
	}

}

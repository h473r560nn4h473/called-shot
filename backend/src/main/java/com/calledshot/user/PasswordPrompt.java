package com.calledshot.user;

import java.io.Console;
import java.util.Optional;

/** 관리자 명령이 비밀번호를 받는 곳. 화면에 보이지 않게 받으며 받을 수 없으면 비어 있다. */
@FunctionalInterface
public interface PasswordPrompt {

	Optional<char[]> read(String label);

	/** 터미널에서 숨겨서 받는다. 터미널이 붙어 있지 않으면(docker compose -T 등) 받지 않는다. */
	static PasswordPrompt console() {
		return label -> {
			Console console = System.console();
			return console == null ? Optional.empty() : Optional.ofNullable(console.readPassword("%s: ", label));
		};
	}

}

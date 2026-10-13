package com.calledshot.user;

import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.calledshot.publicdata.ImportRunner;

/**
 * 실행 인자가 admin 으로 시작하면 관리자 명령을 돌리고 끝낸다. 예: {@code java -jar app.jar admin create a@b.c}.
 * 운영에서는 deploy/admin.sh 가 서비스와 따로 뜨는 컨테이너에서 부른다.
 */
@Component
@RequiredArgsConstructor
class AdminCommandRunner implements ApplicationRunner {

	private final AdminCommand adminCommand;
	private final ImportRunner.ExitHandler exitHandler;

	@Override
	public void run(ApplicationArguments args) {
		List<String> words = args.getNonOptionArgs();
		if (words.isEmpty() || !words.get(0).equals("admin")) {
			return;
		}
		exitHandler.exit(adminCommand.run(words.subList(1, words.size()), PasswordPrompt.console(), System.out));
	}

}

package com.calledshot.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.auth.social.SocialAccountService;

/**
 * 서버가 뜰 때 DB의 관리자 권한을 관리자 명단에 맞춘다. 명단을 바꾸려면 설정을 고치고 다시 시작해야 하므로
 * 시작할 때 한 번 맞추면 된다. 명단에 있고 이메일 인증을 마친 회원만 관리자가 되며 나머지 관리자는 일반 회원이 된다.
 * 관리자는 이메일로만 로그인하므로 관리자가 된 회원의 소셜 연동은 모두 끊는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountSync {

	private final UserRepository userRepository;
	private final AdminEmails adminEmails;
	private final SocialAccountService socialAccountService;
	private final UserAccessCache userAccessCache;

	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void sync() {
		for (User admin : userRepository.findByRole(Role.ADMIN)) {
			if (!isEntitled(admin)) {
				admin.changeRole(Role.USER);
				log.info("관리자 명단에 없어 일반 회원으로 바꿈: userId={}", admin.getId());
			}
		}
		for (User user : userRepository.findByEmailIn(adminEmails.all())) {
			if (!isEntitled(user)) {
				continue;
			}
			if (user.getRole() != Role.ADMIN) {
				user.changeRole(Role.ADMIN);
				log.info("관리자 명단에 있어 관리자로 바꿈: userId={}", user.getId());
			}
			socialAccountService.unlinkAll(user.getId());
		}
		userAccessCache.clear();
	}

	private boolean isEntitled(User user) {
		return user.getStatus() != UserStatus.WITHDRAWN && user.getEmailVerifiedAt() != null
				&& adminEmails.contains(user.getEmail());
	}

}

package com.calledshot.auth.social;

import java.util.concurrent.ThreadLocalRandom;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 소셜 계정과 회원을 잇는다. 처음 보는 소셜 계정이면 그 자리에서 회원을 만든다(자동 가입).
 * 같은 이메일의 기존 회원이 있어도 자동으로 합치지 않는다. 합치려면 로그인한 상태에서 직접 연동해야 한다.
 */
@Service
@RequiredArgsConstructor
public class SocialAccountService {

	private static final int NICKNAME_ATTEMPTS = 5;

	private final SocialAccountRepository socialAccountRepository;
	private final UserRepository userRepository;

	@Transactional
	public User findOrRegister(SocialProfile profile) {
		return socialAccountRepository.findByProviderAndProviderUserId(profile.provider(), profile.providerUserId())
				.flatMap(account -> userRepository.findById(account.getUserId()))
				.orElseGet(() -> register(profile));
	}

	/** 탈퇴할 때 연결을 모두 끊는다. 같은 소셜 계정으로 다시 로그인하면 새 회원이 된다. */
	@Transactional
	public void unlinkAll(Long userId) {
		socialAccountRepository.deleteByUserId(userId);
	}

	private User register(SocialProfile profile) {
		User user = userRepository.save(User.signUpSocial(temporaryNickname()));
		socialAccountRepository.save(SocialAccount.link(user.getId(), profile));
		return user;
	}

	/**
	 * 닉네임은 나중에 마이페이지에서 바꿀 수 있으므로 처음에는 겹치지 않는 임시 닉네임(별 + 숫자 6자리)을 준다.
	 * 뽑기용 RandomGenerator 빈은 테스트에서 결과를 고정하려고 바꿔 끼우므로 여기서는 따로 쓴다.
	 */
	private String temporaryNickname() {
		for (int i = 0; i < NICKNAME_ATTEMPTS; i++) {
			String nickname = "별%06d".formatted(ThreadLocalRandom.current().nextInt(1_000_000));
			if (!userRepository.existsByNickname(nickname)) {
				return nickname;
			}
		}
		throw new IllegalStateException("임시 닉네임을 만들지 못했습니다");
	}

}

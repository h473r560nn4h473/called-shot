package com.calledshot.auth.social;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;
import com.calledshot.user.UserStatus;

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
	private final ProviderTokenCipher tokenCipher;
	private final ApplicationEventPublisher events;

	/**
	 * 연결이 탈퇴한 회원에 남아 있으면(탈퇴와 연동이 동시에 일어난 경우) 그 연결을 지우고 새로 가입시킨다.
	 * 그대로 두면 이 소셜 계정은 로그인도 못 하고 다른 회원에 연동도 영영 할 수 없게 된다.
	 */
	@Transactional
	public User findOrRegister(SocialProfile profile, String refreshToken) {
		Optional<SocialAccount> account = socialAccountRepository
				.findByProviderAndProviderUserId(profile.provider(), profile.providerUserId());
		if (account.isPresent()) {
			Optional<User> user = userRepository.findById(account.get().getUserId())
					.filter(found -> found.getStatus() != UserStatus.WITHDRAWN);
			if (user.isPresent()) {
				account.get().keepRefreshToken(storedToken(profile.provider(), refreshToken));
				return user.get();
			}
			socialAccountRepository.delete(account.get());
			socialAccountRepository.flush();
		}
		return register(profile, refreshToken);
	}

	/** 연동을 시작하기 전에 확인한다. 관리자는 연동할 수 없고 같은 제공자는 하나만 연동할 수 있다. */
	@Transactional(readOnly = true)
	public void checkLinkable(Long userId, SocialProvider provider) {
		if (userRepository.findById(userId).map(User::getRole).filter(role -> role == Role.ADMIN).isPresent()) {
			throw new BusinessException(ErrorCode.ADMIN_SOCIAL_NOT_ALLOWED);
		}
		if (providersOf(userId).contains(provider)) {
			throw new BusinessException(ErrorCode.SOCIAL_PROVIDER_ALREADY_LINKED);
		}
	}

	/**
	 * 로그인한 회원에 소셜 계정을 연결한다. 이미 이 회원에 연결돼 있으면 아무것도 하지 않는다.
	 * 탈퇴와 겹치면 탈퇴한 회원에 연결이 남을 수 있으므로 회원 행을 잠그고 최신 상태(READ COMMITTED)로 확인한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void link(Long userId, SocialProfile profile, String refreshToken) {
		User user = userRepository.findByIdForUpdate(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (user.getRole() == Role.ADMIN) {
			throw new BusinessException(ErrorCode.ADMIN_SOCIAL_NOT_ALLOWED);
		}
		var existing = socialAccountRepository.findByProviderAndProviderUserId(profile.provider(),
				profile.providerUserId());
		if (existing.isPresent()) {
			if (!existing.get().getUserId().equals(userId)) {
				throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_IN_USE);
			}
			existing.get().keepRefreshToken(storedToken(profile.provider(), refreshToken));
			return;
		}
		checkLinkable(userId, profile.provider());
		try {
			socialAccountRepository.saveAndFlush(SocialAccount.link(userId, profile, storedToken(profile.provider(), refreshToken)));
		}
		catch (DataIntegrityViolationException e) {
			// 확인과 저장 사이에 같은 소셜 계정이 다른 회원에 먼저 연결된 경우
			throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_IN_USE);
		}
	}

	/**
	 * 연동을 해제한다. 해제한 뒤에도 로그인할 방법(비밀번호 또는 다른 소셜 계정)이 남아야 한다.
	 * 남은 두 개를 동시에 해제하는 요청이 둘 다 "하나 더 있다"고 판단하지 않도록 회원 행을 잠그고 센다.
	 * 잠근 뒤 최신 상태를 다시 읽어야 하므로 READ COMMITTED 로 둔다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void unlink(Long userId, SocialProvider provider) {
		User user = userRepository.findByIdForUpdate(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		List<SocialAccount> accounts = socialAccountRepository.findByUserIdOrderByProvider(userId);
		SocialAccount target = accounts.stream()
				.filter(account -> account.getProvider() == provider)
				.findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.SOCIAL_ACCOUNT_NOT_LINKED));
		boolean canLogInWithPassword = user.getEmail() != null && user.getPasswordHash() != null;
		if (!canLogInWithPassword && accounts.size() == 1) {
			throw new BusinessException(ErrorCode.LAST_LOGIN_METHOD);
		}
		socialAccountRepository.delete(target);
		events.publishEvent(new ProviderUnlinkRequested(List.of(ProviderUnlinkRequested.Target.of(target))));
	}

	@Transactional(readOnly = true)
	public List<SocialProvider> providersOf(Long userId) {
		return socialAccountRepository.findByUserIdOrderByProvider(userId).stream()
				.map(SocialAccount::getProvider)
				.toList();
	}

	/**
	 * 탈퇴할 때 연결을 모두 끊는다. 제공자 쪽 연결도 끊으므로 같은 소셜 계정으로 다시 로그인하면
	 * 제공자 동의 화면부터 다시 거쳐 새 회원이 된다.
	 */
	@Transactional
	public void unlinkAll(Long userId) {
		List<ProviderUnlinkRequested.Target> targets = socialAccountRepository.findByUserIdOrderByProvider(userId).stream()
				.map(ProviderUnlinkRequested.Target::of)
				.toList();
		socialAccountRepository.deleteByUserId(userId);
		if (!targets.isEmpty()) {
			events.publishEvent(new ProviderUnlinkRequested(targets));
		}
	}

	private User register(SocialProfile profile, String refreshToken) {
		User user = userRepository.save(User.signUpSocial(temporaryNickname()));
		socialAccountRepository.save(SocialAccount.link(user.getId(), profile, storedToken(profile.provider(), refreshToken)));
		return user;
	}

	/** 카카오는 회원 번호와 Admin 키로 끊으므로 토큰을 두지 않는다. 네이버·구글만 암호화해 둔다. */
	private String storedToken(SocialProvider provider, String refreshToken) {
		return refreshToken == null || provider == SocialProvider.KAKAO ? null : tokenCipher.encrypt(refreshToken);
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

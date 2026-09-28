package com.calledshot.user;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.auth.RefreshTokenService;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.util.LikePatterns;
import com.calledshot.global.web.PageResponse;
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.user.dto.AdminUserResponse;

/**
 * 관리자의 회원 관리: 찾기와 정지·해제. 정지하면 모든 기기에서 로그아웃시키고(Refresh 토큰 삭제)
 * 남은 Access 토큰도 상태 캐시를 비워 바로 막는다. 관리자는 정지할 수 없다(명단에서 빼야 한다).
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

	private final UserRepository userRepository;
	private final RefreshTokenService refreshTokenService;
	private final UserAccessCache userAccessCache;
	private final AdminActionLogger actionLogger;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	/** keyword 는 닉네임·이메일 부분 일치. 둘 다 비면 모든 회원. 최신 가입순. */
	@Transactional(readOnly = true)
	public PageResponse<AdminUserResponse> search(String keyword, UserStatus status, Pageable pageable) {
		Specification<User> spec = (root, query, cb) -> cb.conjunction();
		if (keyword != null && !keyword.isBlank()) {
			String pattern = LikePatterns.containing(keyword.strip());
			spec = spec.and((root, query, cb) -> cb.or(cb.like(root.get("nickname"), pattern, LikePatterns.ESCAPE),
					cb.like(root.get("email"), pattern, LikePatterns.ESCAPE)));
		}
		if (status != null) {
			spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
		}
		return PageResponse.of(userRepository.findAll(spec, pageable), AdminUserResponse::from);
	}

	/** days 가 null 이면 무기한. 이미 정지된 회원이면 기간과 사유를 새로 정한다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void suspend(Long adminId, Long userId, Integer days, String reason) {
		User user = lockedMember(userId);
		if (user.getRole() == Role.ADMIN) {
			throw new BusinessException(ErrorCode.CANNOT_SUSPEND_ADMIN);
		}
		user.suspend(days == null ? null : LocalDateTime.now(clock).plusDays(days));
		refreshTokenService.revokeAll(userId);
		userAccessCache.evict(userId);
		actionLogger.log(adminId, AdminAction.SUSPEND, AdminTargetType.USER, userId, reason.strip());
		events.publishEvent(NotificationRequested.to(userId, NotificationType.ACCOUNT_SUSPENDED,
				NotificationTargetType.ACCOUNT, userId, null));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void unsuspend(Long adminId, Long userId) {
		User user = lockedMember(userId);
		if (user.getStatus() != UserStatus.SUSPENDED) {
			throw new BusinessException(ErrorCode.USER_NOT_SUSPENDED);
		}
		user.unsuspend();
		userAccessCache.evict(userId);
		actionLogger.log(adminId, AdminAction.UNSUSPEND, AdminTargetType.USER, userId, null);
	}

	/** 로그인·탈퇴와 겹치지 않게 회원 행을 잠그고 최신 상태를 읽는다. 탈퇴한 회원은 없는 것으로 본다. */
	private User lockedMember(Long userId) {
		return userRepository.findByIdForUpdate(userId)
				.filter(user -> user.getStatus() != UserStatus.WITHDRAWN)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

}

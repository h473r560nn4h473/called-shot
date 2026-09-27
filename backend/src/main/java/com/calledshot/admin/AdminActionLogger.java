package com.calledshot.admin;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.user.UserRepository;

/**
 * 관리자 조치를 이력에 남긴다. 조치와 같은 트랜잭션 안에서만 부를 수 있어서(MANDATORY)
 * 조치가 실패해 되돌려지면 이력도 함께 사라지고 조치가 저장되면 이력도 반드시 남는다.
 */
@Component
@RequiredArgsConstructor
public class AdminActionLogger {

	private final AdminActionLogRepository logRepository;
	private final UserRepository userRepository;

	@Transactional(propagation = Propagation.MANDATORY)
	public void log(Long adminId, AdminAction action, AdminTargetType targetType, Long targetId, String memo) {
		logRepository.save(AdminActionLog.of(userRepository.getReferenceById(adminId), action, targetType, targetId,
				memo));
	}

}

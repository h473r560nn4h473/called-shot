package com.calledshot.notification;

import java.util.List;

/**
 * 알림을 보내 달라는 이벤트. 각 서비스가 발행하고 그 트랜잭션이 커밋된 뒤에 NotificationListener 가 저장한다.
 * actorId 는 알림을 일으킨 회원(관리자 처리 결과는 null). 행위자 본인은 받는 사람에서 빠진다.
 */
public record NotificationRequested(NotificationType type, List<Long> recipientIds, NotificationTargetType targetType,
		Long targetId, Long actorId) {

	public static NotificationRequested to(Long recipientId, NotificationType type, NotificationTargetType targetType,
			Long targetId, Long actorId) {
		return new NotificationRequested(type, List.of(recipientId), targetType, targetId, actorId);
	}

}

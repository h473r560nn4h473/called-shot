package com.calledshot.notification;

import java.util.List;
import java.util.Objects;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 알림 저장. 원래 요청이 커밋된 뒤에 새 트랜잭션으로 저장하므로 요청이 실패해 되돌려지면 알림도 생기지 않는다.
 * 여기서 저장이 실패해도 이미 끝난 요청은 그대로 성공하며 스프링이 오류를 로그로 남긴다.
 */
@Component
@RequiredArgsConstructor
public class NotificationListener {

	private final NotificationRepository notificationRepository;
	private final UserRepository userRepository;

	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void on(NotificationRequested event) {
		User actor = event.actorId() == null ? null : userRepository.getReferenceById(event.actorId());
		List<Notification> notifications = event.recipientIds().stream()
				.filter(Objects::nonNull)
				.filter(recipientId -> !recipientId.equals(event.actorId()))
				.distinct()
				.map(recipientId -> Notification.of(recipientId, event.type(), event.targetType(), event.targetId(),
						actor))
				.toList();
		notificationRepository.saveAll(notifications);
	}

}

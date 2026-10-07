package com.calledshot.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.notification.dto.NotificationResponse;

/** 내 알림 보기·읽음 처리. 알림 만들기는 NotificationListener 가 한다. */
@Service
@RequiredArgsConstructor
public class NotificationService {

	private final NotificationRepository notificationRepository;
	private final NotificationDestinations notificationDestinations;
	private final Clock clock;

	@Transactional(readOnly = true)
	public PageResponse<NotificationResponse> list(Long userId, Pageable pageable) {
		Page<Notification> page = notificationRepository.findByRecipientIdOrderByIdDesc(userId, pageable);
		Map<Long, NotificationDestination> destinations = notificationDestinations.resolve(page.getContent());
		return PageResponse.of(page, n -> NotificationResponse.from(n, destinations.get(n.getId())));
	}

	@Transactional(readOnly = true)
	public long unreadCount(Long userId) {
		return notificationRepository.countByRecipientIdAndReadAtIsNull(userId);
	}

	/** 이미 읽은 알림을 다시 읽어도 성공. 남의 알림이나 없는 알림은 404. */
	@Transactional
	public void read(Long userId, Long notificationId) {
		if (notificationRepository.markRead(notificationId, userId, LocalDateTime.now(clock)) == 0
				&& !notificationRepository.existsByIdAndRecipientId(notificationId, userId)) {
			throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
		}
	}

	@Transactional
	public void readAll(Long userId) {
		notificationRepository.markAllRead(userId, LocalDateTime.now(clock));
	}

}

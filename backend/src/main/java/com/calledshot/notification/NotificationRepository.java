package com.calledshot.notification;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	@EntityGraph(attributePaths = {"actor", "actor.profileImage"})
	Page<Notification> findByRecipientIdOrderByIdDesc(Long recipientId, Pageable pageable);

	long countByRecipientIdAndReadAtIsNull(Long recipientId);

	boolean existsByIdAndRecipientId(Long id, Long recipientId);

	/** 아직 안 읽은 내 알림만 읽음으로. 이미 읽었으면 처음 읽은 시각을 그대로 둔다. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Notification n SET n.readAt = :now"
			+ " WHERE n.id = :id AND n.recipientId = :recipientId AND n.readAt IS NULL")
	int markRead(Long id, Long recipientId, LocalDateTime now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Notification n SET n.readAt = :now WHERE n.recipientId = :recipientId AND n.readAt IS NULL")
	int markAllRead(Long recipientId, LocalDateTime now);

	/** 기준보다 먼저 만든 알림을 한 번에 최대 1000개 지운다(지운 수를 돌려준다). */
	@Transactional
	@Modifying
	@Query(value = "DELETE FROM notification WHERE created_at < :cutoff LIMIT 1000", nativeQuery = true)
	int deleteCreatedBefore(LocalDateTime cutoff);

}

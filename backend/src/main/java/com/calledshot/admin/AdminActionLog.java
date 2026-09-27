package com.calledshot.admin;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.calledshot.user.User;

/** 관리자 조치 한 건. memo 는 사유 등 덧붙일 말(없으면 null). */
@Getter
@Entity
@Table(name = "admin_action_log")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminActionLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "admin_id", nullable = false)
	private User admin;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private AdminAction action;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 20)
	private AdminTargetType targetType;

	@Column(name = "target_id", nullable = false)
	private Long targetId;

	@Column(length = 500)
	private String memo;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static AdminActionLog of(User admin, AdminAction action, AdminTargetType targetType, Long targetId,
			String memo) {
		AdminActionLog log = new AdminActionLog();
		log.admin = admin;
		log.action = action;
		log.targetType = targetType;
		log.targetId = targetId;
		log.memo = memo;
		return log;
	}

}

package com.calledshot.vote;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 회원 한 명이 대상 하나에 준 표. */
@Getter
@Entity
@Table(name = "vote")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Vote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 10)
	private VoteTargetType targetType;

	@Column(name = "target_id", nullable = false)
	private Long targetId;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(nullable = false)
	private int value;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static Vote cast(VoteTargetType targetType, Long targetId, Long userId, VoteType type) {
		Vote vote = new Vote();
		vote.targetType = targetType;
		vote.targetId = targetId;
		vote.userId = userId;
		vote.value = type.getValue();
		return vote;
	}

	public VoteType type() {
		return VoteType.of(value);
	}

	public void change(VoteType type) {
		this.value = type.getValue();
	}

}

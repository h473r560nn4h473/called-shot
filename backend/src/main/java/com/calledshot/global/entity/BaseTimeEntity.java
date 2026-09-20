package com.calledshot.global.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;

import lombok.Getter;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 생성·수정 시각을 JPA Auditing으로 자동 기록하는 엔티티의 공통 부모. */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseTimeEntity {

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	/**
	 * 컬럼 값은 그대로인데 수정으로 쳐야 할 때(연관 목록만 바뀐 경우 등) 부른다. 엔티티를 "바뀜"으로 만들어
	 * 저장할 때 수정 시각이 다시 기록되게 한다(실제 값은 저장 직전에 Auditing 이 채운다).
	 */
	protected void markModified() {
		this.updatedAt = LocalDateTime.now();
	}

}

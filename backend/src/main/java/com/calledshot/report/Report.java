package com.calledshot.report;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.moderation.ModerationTargetType;
import com.calledshot.user.User;

/** 신고 한 건. 대상은 종류+id 로 가리킨다(종류마다 테이블이 달라 외래키는 없다). */
@Getter
@Entity
@Table(name = "report")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 10)
	private ModerationTargetType targetType;

	@Column(name = "target_id", nullable = false)
	private Long targetId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "reporter_id", nullable = false)
	private User reporter;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ReportReason reason;

	@Column(length = 500)
	private String detail;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ReportStatus status;

	@Column(name = "handled_by")
	private Long handledBy;

	@Column(name = "handled_at")
	private LocalDateTime handledAt;

	public static Report file(ModerationTargetType targetType, Long targetId, User reporter, ReportReason reason,
			String detail) {
		Report report = new Report();
		report.targetType = targetType;
		report.targetId = targetId;
		report.reporter = reporter;
		report.reason = reason;
		report.detail = detail;
		report.status = ReportStatus.PENDING;
		return report;
	}

}

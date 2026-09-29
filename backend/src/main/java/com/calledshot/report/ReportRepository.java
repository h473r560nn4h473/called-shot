package com.calledshot.report;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.calledshot.moderation.ModerationTargetType;

public interface ReportRepository extends JpaRepository<Report, Long> {

	boolean existsByTargetTypeAndTargetIdAndReporterId(ModerationTargetType targetType, Long targetId, Long reporterId);

	long countByTargetTypeAndTargetIdAndStatus(ModerationTargetType targetType, Long targetId, ReportStatus status);

	/** 처리 전 신고를 대상별로 묶어 신고가 많은 대상부터(같으면 최근에 신고된 대상부터). */
	@Query(value = "SELECT r.targetType AS targetType, r.targetId AS targetId, COUNT(r) AS reportCount,"
			+ " MAX(r.createdAt) AS lastReportedAt FROM Report r WHERE r.status = :status"
			+ " GROUP BY r.targetType, r.targetId ORDER BY COUNT(r) DESC, MAX(r.id) DESC",
			countQuery = "SELECT COUNT(*) FROM (SELECT r.targetType AS targetType, r.targetId AS targetId FROM Report r"
					+ " WHERE r.status = :status GROUP BY r.targetType, r.targetId)")
	Page<ReportGroup> findGroups(ReportStatus status, Pageable pageable);

	@EntityGraph(attributePaths = {"reporter", "reporter.profileImage"})
	List<Report> findByTargetTypeAndTargetIdAndStatusOrderByIdAsc(ModerationTargetType targetType, Long targetId,
			ReportStatus status);

	@Query("SELECT r.reporter.id FROM Report r WHERE r.targetType = :targetType AND r.targetId = :targetId"
			+ " AND r.status = com.calledshot.report.ReportStatus.PENDING")
	List<Long> findPendingReporterIds(ModerationTargetType targetType, Long targetId);

	/** 대상의 처리 전 신고를 한꺼번에 처리 완료로 바꾼다. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Report r SET r.status = :status, r.handledBy = :adminId, r.handledAt = :now, r.updatedAt = :now"
			+ " WHERE r.targetType = :targetType AND r.targetId = :targetId"
			+ " AND r.status = com.calledshot.report.ReportStatus.PENDING")
	int closePending(ModerationTargetType targetType, Long targetId, ReportStatus status, Long adminId, LocalDateTime now);

	interface ReportGroup {

		ModerationTargetType getTargetType();

		Long getTargetId();

		long getReportCount();

		LocalDateTime getLastReportedAt();

	}

}

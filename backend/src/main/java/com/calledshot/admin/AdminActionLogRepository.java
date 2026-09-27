package com.calledshot.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AdminActionLogRepository extends JpaRepository<AdminActionLog, Long> {

	/** 비어 있는(null) 조건은 거르지 않는다. 최신순. */
	@EntityGraph(attributePaths = {"admin", "admin.profileImage"})
	@Query("SELECT l FROM AdminActionLog l WHERE (:action IS NULL OR l.action = :action)"
			+ " AND (:targetType IS NULL OR l.targetType = :targetType)"
			+ " AND (:targetId IS NULL OR l.targetId = :targetId)"
			+ " AND (:adminId IS NULL OR l.admin.id = :adminId) ORDER BY l.id DESC")
	Page<AdminActionLog> search(AdminAction action, AdminTargetType targetType, Long targetId, Long adminId,
			Pageable pageable);

}

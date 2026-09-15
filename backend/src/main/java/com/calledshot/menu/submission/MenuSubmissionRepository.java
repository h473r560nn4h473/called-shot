package com.calledshot.menu.submission;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuSubmissionRepository extends JpaRepository<MenuSubmission, Long> {

	@EntityGraph(attributePaths = {"restaurant", "image"})
	Page<MenuSubmission> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

}

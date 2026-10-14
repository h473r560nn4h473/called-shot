package com.calledshot.pick;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface PickLogRepository extends JpaRepository<PickLog, Long> {

	/** 한 번에 1000건씩 지운다. 지운 건수를 돌려준다. */
	@Transactional
	@Modifying
	@Query(value = "DELETE FROM pick_log WHERE created_at < :cutoff LIMIT 1000", nativeQuery = true)
	int deleteCreatedBefore(LocalDateTime cutoff);

}

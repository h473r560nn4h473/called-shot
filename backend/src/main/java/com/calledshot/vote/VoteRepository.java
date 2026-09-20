package com.calledshot.vote;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteRepository extends JpaRepository<Vote, Long> {

	Optional<Vote> findByTargetTypeAndTargetIdAndUserId(VoteTargetType targetType, Long targetId, Long userId);

	/** 목록 한 페이지에서 내가 준 표를 한 번에 읽는다. */
	List<Vote> findByTargetTypeAndUserIdAndTargetIdIn(VoteTargetType targetType, Long userId,
			Collection<Long> targetIds);

}

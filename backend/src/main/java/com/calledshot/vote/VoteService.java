package com.calledshot.vote;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.vote.dto.VoteResult;

/**
 * 추천·비추천. 같은 버튼을 다시 누르면 취소하고 반대 버튼을 누르면 전환한다. 자기 글에는 할 수 없다.
 * 대상 글 행을 잠그고 처리하므로 같은 사람이 동시에 여러 번 눌러도 표는 하나 이하이고 추천 수도 어긋나지 않는다.
 * 잠근 뒤 최신 표를 읽어야 하므로 READ COMMITTED 로 둔다.
 */
@Service
public class VoteService {

	private final VoteRepository voteRepository;
	private final Map<VoteTargetType, VoteTarget> targets = new EnumMap<>(VoteTargetType.class);

	public VoteService(VoteRepository voteRepository, List<VoteTarget> targets) {
		this.voteRepository = voteRepository;
		targets.forEach(target -> this.targets.put(target.type(), target));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public VoteResult vote(VoteTargetType targetType, Long targetId, Long userId, VoteType choice) {
		VoteTarget voteTarget = targets.get(targetType);
		Votable target = voteTarget.lockForVote(targetId);
		if (target.authorId().equals(userId)) {
			throw new BusinessException(ErrorCode.CANNOT_VOTE_OWN);
		}
		Optional<Vote> existing = voteRepository.findByTargetTypeAndTargetIdAndUserId(targetType, targetId, userId);
		Counts delta = new Counts();
		VoteType myVote;
		if (existing.isEmpty()) {
			voteRepository.save(Vote.cast(targetType, targetId, userId, choice));
			delta.add(choice, 1);
			myVote = choice;
		}
		else if (existing.get().type() == choice) {
			voteRepository.delete(existing.get());
			delta.add(choice, -1);
			myVote = null;
		}
		else {
			delta.add(existing.get().type(), -1);
			existing.get().change(choice);
			delta.add(choice, 1);
			myVote = choice;
		}
		voteTarget.addVotes(targetId, delta.up, delta.down);
		// 잠근 뒤 읽은 값이 최신이므로 바뀐 만큼만 더해 응답한다.
		return new VoteResult(target.getUpCount() + delta.up, target.getDownCount() + delta.down, myVote);
	}

	/** 목록에 "내가 누른 표"를 함께 보여 줄 때 쓴다. 로그인하지 않았으면 빈 결과. */
	@Transactional(readOnly = true)
	public Map<Long, VoteType> myVotes(VoteTargetType targetType, Long userId, Collection<Long> targetIds) {
		if (userId == null || targetIds.isEmpty()) {
			return Map.of();
		}
		return voteRepository.findByTargetTypeAndUserIdAndTargetIdIn(targetType, userId, targetIds).stream()
				.collect(Collectors.toMap(Vote::getTargetId, Vote::type));
	}

	/** 이번 처리로 바뀌는 추천·비추천 수 */
	private static final class Counts {

		int up;
		int down;

		void add(VoteType type, int amount) {
			if (type == VoteType.UP) {
				up += amount;
			}
			else {
				down += amount;
			}
		}

	}

}

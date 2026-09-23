package com.calledshot.vote;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.security.AuthUser;
import com.calledshot.vote.dto.VoteRequest;
import com.calledshot.vote.dto.VoteResult;

/** 같은 표를 다시 보내면 취소된다(누를 때마다 켜고 끄는 버튼). */
@RestController
@RequiredArgsConstructor
public class VoteController {

	private final VoteService voteService;

	@PostMapping("/api/posts/{id}/votes")
	public VoteResult votePost(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody VoteRequest request) {
		return voteService.vote(VoteTargetType.POST, id, authUser.id(), request.type());
	}

	@PostMapping("/api/reviews/{id}/votes")
	public VoteResult voteReview(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody VoteRequest request) {
		return voteService.vote(VoteTargetType.REVIEW, id, authUser.id(), request.type());
	}

}

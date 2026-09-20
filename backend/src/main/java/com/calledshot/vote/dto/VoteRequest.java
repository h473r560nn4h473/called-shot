package com.calledshot.vote.dto;

import jakarta.validation.constraints.NotNull;

import com.calledshot.vote.VoteType;

public record VoteRequest(@NotNull(message = "UP 또는 DOWN 을 골라 주세요.") VoteType type) {
}

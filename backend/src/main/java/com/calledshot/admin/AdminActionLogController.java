package com.calledshot.admin;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.global.web.PageResponse;
import com.calledshot.user.dto.AuthorResponse;

/** 관리자 조치 이력. 조건은 모두 선택(조치 종류·대상·관리자). */
@RestController
@RequiredArgsConstructor
public class AdminActionLogController {

	private final AdminActionLogRepository logRepository;

	public record AdminActionLogResponse(Long id, AuthorResponse admin, AdminAction action, AdminTargetType targetType,
			Long targetId, String memo, LocalDateTime createdAt) {

		static AdminActionLogResponse from(AdminActionLog log) {
			return new AdminActionLogResponse(log.getId(), AuthorResponse.from(log.getAdmin()), log.getAction(),
					log.getTargetType(), log.getTargetId(), log.getMemo(), log.getCreatedAt());
		}

	}

	@GetMapping("/api/admin/action-logs")
	public PageResponse<AdminActionLogResponse> search(@RequestParam(required = false) AdminAction action,
			@RequestParam(required = false) AdminTargetType targetType,
			@RequestParam(required = false) Long targetId,
			@RequestParam(required = false) Long adminId,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return PageResponse.of(logRepository.search(action, targetType, targetId, adminId, PageRequest.of(page, size)),
				AdminActionLogResponse::from);
	}

}

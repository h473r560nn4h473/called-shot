package com.calledshot.auth.verification;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.auth.verification.dto.VerificationConfirmRequest;
import com.calledshot.auth.verification.dto.VerificationRequest;
import com.calledshot.auth.verification.dto.VerificationTokenResponse;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/email-verifications")
public class EmailVerificationController {

	private final EmailVerificationService emailVerificationService;
	private final AsyncVerificationRequester asyncVerificationRequester;

	/** 처리는 따로 하므로 "접수됨"(202)으로 바로 답한다. 가입 여부와 상관없이 항상 같은 응답이다. */
	@PostMapping
	public ResponseEntity<Void> request(@Valid @RequestBody VerificationRequest request) {
		asyncVerificationRequester.request(request.email(), request.purpose());
		return ResponseEntity.accepted().build();
	}

	@PostMapping("/confirm")
	public VerificationTokenResponse confirm(@Valid @RequestBody VerificationConfirmRequest request) {
		return new VerificationTokenResponse(
				emailVerificationService.confirm(request.email(), request.purpose(), request.code()));
	}

}

package com.calledshot.auth.verification;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.auth.verification.dto.VerificationConfirmRequest;
import com.calledshot.auth.verification.dto.VerificationRequest;
import com.calledshot.auth.verification.dto.VerificationTokenResponse;
import com.calledshot.global.security.SecureTokens;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/email-verifications")
public class EmailVerificationController {

	private final EmailVerificationService emailVerificationService;
	private final AsyncVerificationRequester asyncVerificationRequester;
	private final VerificationTicketCookie ticketCookie;

	/**
	 * 처리는 따로 하므로 "접수됨"(202)으로 바로 답한다. 가입 여부나 한도와 상관없이 항상 같은 응답과 표 쿠키를 준다.
	 * 표는 브라우저에 있던 것을 다시 쓰고 없으면 새로 만든다.
	 * 표와 접속 IP 는 요청 스레드에서 구해 원문 대신 해시로 넘긴다(IP 는 {@link ClientKey}).
	 */
	@PostMapping
	public ResponseEntity<Void> request(@Valid @RequestBody VerificationRequest request, HttpServletRequest http) {
		String rawTicket = ticketCookie.read(http, request.purpose()).orElseGet(SecureTokens::newToken);
		asyncVerificationRequester.request(request.email(), request.purpose(),
				SecureTokens.sha256Hex(rawTicket), ClientKey.of(http.getRemoteAddr()));
		return ResponseEntity.accepted()
				.header(HttpHeaders.SET_COOKIE, ticketCookie.create(request.purpose(), rawTicket).toString())
				.build();
	}

	@PostMapping("/confirm")
	public VerificationTokenResponse confirm(@Valid @RequestBody VerificationConfirmRequest request, HttpServletRequest http) {
		String ticketHash = ticketCookie.read(http, request.purpose()).map(SecureTokens::sha256Hex).orElse(null);
		return new VerificationTokenResponse(
				emailVerificationService.confirm(request.email(), request.purpose(), request.code(), ticketHash));
	}

}

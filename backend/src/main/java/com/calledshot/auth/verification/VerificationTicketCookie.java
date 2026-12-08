package com.calledshot.auth.verification;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 인증코드를 요청한 브라우저에 주는 표. 코드는 이 표를 가진 브라우저에서만 확인할 수 있어서
 * 남이 내 주소로 틀린 코드를 넣어 내 코드를 못 쓰게 만들 수 없다.
 *
 * <p>자바스크립트가 읽지 못하게(HttpOnly) HTTPS로만(Secure) 다른 사이트 요청에는 실리지 않게(SameSite=Strict)
 * 인증코드 API로 갈 때만 보낸다. 가입과 비밀번호 찾기를 한 브라우저에서 같이 해도 서로 덮지 않게 용도마다 이름이 다르다.
 *
 * <p>다시 요청할 때 브라우저에 이미 표가 있으면 그 표를 그대로 쓴다. 한도에 걸려 새 코드가 안 가도 앞서 받은 코드를 확인할 수 있게 한다.
 */
@Component
public class VerificationTicketCookie {

	private static final String PATH = "/api/auth/email-verifications";
	// SecureTokens.newToken() 이 만드는 모양(43자 base64url). 다른 값은 없는 것으로 본다.
	private static final Pattern TICKET = Pattern.compile("[A-Za-z0-9_-]{43}");

	public static String name(VerificationPurpose purpose) {
		return "verification_" + purpose.name().toLowerCase(Locale.ROOT);
	}

	public ResponseCookie create(VerificationPurpose purpose, String rawTicket) {
		return ResponseCookie.from(name(purpose), rawTicket)
				.httpOnly(true)
				.secure(true)
				.sameSite("Strict")
				.path(PATH)
				.maxAge(EmailVerificationService.CODE_TTL)
				.build();
	}

	public Optional<String> read(HttpServletRequest request, VerificationPurpose purpose) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return Optional.empty();
		}
		return Arrays.stream(cookies)
				.filter(cookie -> cookie.getName().equals(name(purpose)))
				.map(Cookie::getValue)
				.filter(value -> TICKET.matcher(value).matches())
				.findFirst();
	}

}

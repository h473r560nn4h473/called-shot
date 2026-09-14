package com.calledshot.auth.social;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import com.calledshot.global.security.JwtProperties;

/**
 * 소셜 로그인 인가 요청(state 등)을 서버 세션 대신 브라우저 쿠키에 보관한다(STATELESS 유지).
 *
 * <p>쿠키 값은 서버만 아는 키로 서명(HMAC-SHA256)하고 서명이 맞을 때만 객체로 되돌린다.
 * 서명 없이 쿠키를 그대로 역직렬화하면 조작한 쿠키 하나로 서버에서 임의 코드를 실행시키는 공격이 가능하다.
 * 콜백의 state 파라미터가 쿠키 속 state와 같을 때만 인정하므로 남이 시작한 로그인의 콜백 URL을 열어도 로그인되지 않는다.
 *
 * <p>SameSite=Lax 인 이유: 제공자 화면에서 돌아오는 요청은 다른 사이트에서 시작된 이동이라 Strict 쿠키는 실리지 않는다.
 */
@Component
public class SignedCookieAuthorizationRequestRepository
		implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

	public static final String COOKIE_NAME = "oauth2_auth_request";
	/** 연동하기로 시작한 인가 요청에 실리는 연동할 회원 id */
	public static final String LINK_USER_ID = "link_user_id";

	private static final String COOKIE_PATH = "/api";
	private static final Duration MAX_AGE = Duration.ofMinutes(3);
	private static final String REQUEST_ATTRIBUTE = SignedCookieAuthorizationRequestRepository.class.getName() + ".linkUserId";
	private static final String HMAC = "HmacSHA256";
	// 역직렬화할 수 있는 클래스를 인가 요청에 들어 있는 것으로만 제한한다(서명 키가 새더라도 피해를 줄이는 두 번째 방어선).
	private static final ObjectInputFilter CLASS_FILTER = ObjectInputFilter.Config.createFilter(
			"org.springframework.security.oauth2.core.**;java.util.**;java.lang.**;maxdepth=10;!*");

	private final byte[] signingKey;
	private final Clock clock;

	public SignedCookieAuthorizationRequestRepository(JwtProperties jwtProperties, Clock clock) {
		// JWT 서명 키를 그대로 쓰지 않고 용도 이름을 섞어 이 쿠키 전용 키를 따로 만든다.
		this.signingKey = hmac(Base64.getDecoder().decode(jwtProperties.secret()),
				"oauth2-authorization-request".getBytes(StandardCharsets.UTF_8));
		this.clock = clock;
	}

	/** 진행 중인 소셜 로그인·연동을 버리게 하는 만료 쿠키(로그아웃할 때 함께 보낸다). */
	public static ResponseCookie expiredCookie() {
		return cookie("", Duration.ZERO);
	}

	/** 연동하기로 시작한 콜백이면 연동할 회원 id 이고 아니면 null. removeAuthorizationRequest 이후 같은 요청 안에서만 읽힌다. */
	public static Long linkUserIdOf(HttpServletRequest request) {
		return (Long) request.getAttribute(REQUEST_ATTRIBUTE);
	}

	@Override
	public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
		String state = request.getParameter("state");
		Cookie cookie = WebUtils.getCookie(request, COOKIE_NAME);
		if (state == null || cookie == null) {
			return null;
		}
		OAuth2AuthorizationRequest authorizationRequest = decode(cookie.getValue());
		return authorizationRequest != null && state.equals(authorizationRequest.getState()) ? authorizationRequest : null;
	}

	@Override
	public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request,
			HttpServletResponse response) {
		if (authorizationRequest == null) {
			expireCookie(response);
			return;
		}
		response.addHeader(HttpHeaders.SET_COOKIE, cookie(encode(authorizationRequest), MAX_AGE).toString());
	}

	@Override
	public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
			HttpServletResponse response) {
		OAuth2AuthorizationRequest authorizationRequest = loadAuthorizationRequest(request);
		expireCookie(response);
		if (authorizationRequest != null && authorizationRequest.getAttribute(LINK_USER_ID) instanceof Long userId) {
			request.setAttribute(REQUEST_ATTRIBUTE, userId);
		}
		return authorizationRequest;
	}

	/** 쿠키 값 = base64url(발급 시각 8바이트 + 직렬화한 인가 요청) + "." + base64url(서명) */
	private String encode(OAuth2AuthorizationRequest authorizationRequest) {
		ByteArrayOutputStream serialized = new ByteArrayOutputStream();
		try (ObjectOutputStream out = new ObjectOutputStream(serialized)) {
			out.writeObject(authorizationRequest);
		}
		catch (IOException e) {
			throw new IllegalStateException("인가 요청을 저장할 수 없습니다", e);
		}
		byte[] payload = ByteBuffer.allocate(Long.BYTES + serialized.size())
				.putLong(clock.millis())
				.put(serialized.toByteArray())
				.array();
		Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
		return base64.encodeToString(payload) + "." + base64.encodeToString(hmac(signingKey, payload));
	}

	/** 서명이 틀리거나 오래됐거나 형식이 깨졌으면 null. 서명을 확인하기 전에는 절대 역직렬화하지 않는다. */
	private OAuth2AuthorizationRequest decode(String value) {
		int dot = value.indexOf('.');
		if (dot < 0) {
			return null;
		}
		try {
			byte[] payload = Base64.getUrlDecoder().decode(value.substring(0, dot));
			byte[] signature = Base64.getUrlDecoder().decode(value.substring(dot + 1));
			if (!MessageDigest.isEqual(signature, hmac(signingKey, payload)) || payload.length <= Long.BYTES) {
				return null;
			}
			long issuedAt = ByteBuffer.wrap(payload).getLong();
			if (clock.millis() - issuedAt > MAX_AGE.toMillis()) {
				return null;
			}
			try (ObjectInputStream in = new ObjectInputStream(
					new ByteArrayInputStream(Arrays.copyOfRange(payload, Long.BYTES, payload.length)))) {
				in.setObjectInputFilter(CLASS_FILTER);
				return in.readObject() instanceof OAuth2AuthorizationRequest request ? request : null;
			}
		}
		catch (IllegalArgumentException | IOException | ClassNotFoundException e) {
			return null;
		}
	}

	private void expireCookie(HttpServletResponse response) {
		response.addHeader(HttpHeaders.SET_COOKIE, expiredCookie().toString());
	}

	private static ResponseCookie cookie(String value, Duration maxAge) {
		return ResponseCookie.from(COOKIE_NAME, value)
				.httpOnly(true)
				.secure(true)
				.sameSite("Lax")
				.path(COOKIE_PATH)
				.maxAge(maxAge)
				.build();
	}

	private static byte[] hmac(byte[] key, byte[] data) {
		try {
			Mac mac = Mac.getInstance(HMAC);
			mac.init(new SecretKeySpec(key, HMAC));
			return mac.doFinal(data);
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

}

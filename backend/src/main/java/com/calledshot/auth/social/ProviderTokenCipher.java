package com.calledshot.auth.social;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import com.calledshot.global.security.JwtProperties;

/**
 * 제공자 Refresh 토큰을 DB 에 그대로 두지 않도록 AES-GCM 으로 암호화한다.
 * 비밀값을 늘리지 않으려고 JWT 서명 키에 용도 이름을 섞어 이 용도 전용 키를 만든다(JWT 키를 바꾸면 저장된 토큰은 못 쓴다).
 */
@Component
public class ProviderTokenCipher {

	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;

	private final SecretKeySpec key;
	private final SecureRandom random = new SecureRandom();

	public ProviderTokenCipher(JwtProperties jwtProperties) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(Base64.getDecoder().decode(jwtProperties.secret()), "HmacSHA256"));
			this.key = new SecretKeySpec(mac.doFinal("provider-refresh-token".getBytes(StandardCharsets.UTF_8)), "AES");
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("토큰 암호화 키를 만들 수 없습니다", e);
		}
	}

	/** 값 = base64(IV 12바이트 + 암호문·인증 태그) */
	public String encrypt(String plain) {
		try {
			byte[] iv = new byte[IV_BYTES];
			random.nextBytes(iv);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
			byte[] sealed = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array());
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("토큰을 암호화할 수 없습니다", e);
		}
	}

	/** 키가 바뀌었거나 값이 망가졌으면 null(그 토큰으로는 연결을 끊을 수 없다). */
	public String decrypt(String stored) {
		try {
			byte[] data = Base64.getDecoder().decode(stored);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES));
			return new String(cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES), StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException | IllegalArgumentException e) {
			return null;
		}
	}

}

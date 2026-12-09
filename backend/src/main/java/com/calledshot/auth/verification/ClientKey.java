package com.calledshot.auth.verification;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.regex.Pattern;

import com.calledshot.global.security.SecureTokens;

/**
 * 발송 한도를 세는 접속 IP 의 해시. IP 원문은 남기지 않는다.
 *
 * <p>IPv4 는 주소 하나를 한 곳으로 본다. IPv6 는 앞 64비트(/64)를 한 곳으로 본다. IPv6 사용자는 보통 /64 하나를
 * 통째로 받아 주소를 바꿔 가며 보낼 수 있고 /64 는 집이나 휴대폰 한 가입자 단위라 더 넓게 묶으면 남과 같이 세게 된다.
 */
public final class ClientKey {

	// 이 모양(16진수나 콜론으로 시작하고 16진수·콜론·점만 있음)이면 InetAddress 가 이름 조회(DNS) 없이 글자로만 푼다
	private static final Pattern IPV6_TEXT = Pattern.compile("[0-9A-Fa-f:][0-9A-Fa-f:.]*");

	private ClientKey() {
	}

	public static String of(String remoteAddr) {
		return SecureTokens.sha256Hex(group(remoteAddr));
	}

	private static String group(String remoteAddr) {
		if (remoteAddr == null || remoteAddr.indexOf(':') < 0) {
			return String.valueOf(remoteAddr);
		}
		// 링크 로컬 주소에 붙는 영역 표시(%eth0)는 뗀다
		String text = remoteAddr.split("%", 2)[0];
		if (!IPV6_TEXT.matcher(text).matches()) {
			return remoteAddr;
		}
		try {
			InetAddress address = InetAddress.getByName(text);
			if (address instanceof Inet4Address) {
				return address.getHostAddress();
			}
			return HexFormat.of().formatHex(Arrays.copyOf(address.getAddress(), 8)) + "/64";
		}
		catch (UnknownHostException e) {
			return remoteAddr;
		}
	}

}

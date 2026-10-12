package com.calledshot.auth.social;

import java.util.List;

/** 우리 쪽 연결을 지웠으니 제공자 쪽 연결도 끊어 달라는 알림. 지운 행의 값을 미리 옮겨 담는다. */
public record ProviderUnlinkRequested(List<Target> targets) {

	public record Target(SocialProvider provider, String providerUserId, String refreshTokenEnc) {

		static Target of(SocialAccount account) {
			return new Target(account.getProvider(), account.getProviderUserId(), account.getRefreshTokenEnc());
		}

	}

}

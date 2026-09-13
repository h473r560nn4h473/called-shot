package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

class SocialProfileTest {

	@Test
	void readsGoogleSubject() {
		SocialProfile profile = SocialProfile.from("google", Map.of("sub", "1098765", "name", "별빛"));

		assertThat(profile).isEqualTo(new SocialProfile(SocialProvider.GOOGLE, "1098765"));
	}

	@Test
	void readsNaverIdInsideResponse() {
		SocialProfile profile = SocialProfile.from("naver",
				Map.of("resultcode", "00", "response", Map.of("id", "nv-abc", "nickname", "별빛")));

		assertThat(profile).isEqualTo(new SocialProfile(SocialProvider.NAVER, "nv-abc"));
	}

	@Test
	void readsKakaoNumericId() {
		SocialProfile profile = SocialProfile.from("kakao", Map.of("id", 4242424242L));

		assertThat(profile).isEqualTo(new SocialProfile(SocialProvider.KAKAO, "4242424242"));
	}

	@Test
	void missingIdIsRejected() {
		assertThatThrownBy(() -> SocialProfile.from("google", Map.of("name", "별빛")))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> SocialProfile.from("naver", Map.of("resultcode", "00")))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void unknownProviderIsRejected() {
		assertThatThrownBy(() -> SocialProfile.from("facebook", Map.of("id", "1")))
				.isInstanceOf(IllegalArgumentException.class);
	}

}

package com.calledshot.location;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.global.geo.GeoPoint;
import com.calledshot.kakao.KakaoApiException;
import com.calledshot.support.KakaoEnabledTest;

class GeocodeControllerTest extends KakaoEnabledTest {

	private ResultActions geocode(String query) throws Exception {
		return mockMvc.perform(get("/api/geocode").param("query", query));
	}

	@Test
	void addressMatchWins() throws Exception {
		when(kakaoLocalClient.findAddress("서울 영등포구 선유로9길 30"))
				.thenReturn(Optional.of(new GeoPoint(37.5178, 126.8863)));

		geocode("서울 영등포구 선유로9길 30")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lat").value(37.5178))
				.andExpect(jsonPath("$.lng").value(126.8863))
				.andExpect(jsonPath("$.label").value("서울 영등포구 선유로9길 30"));
		verify(kakaoLocalClient, never()).findPlace(any());
	}

	@Test
	void fallsBackToPlaceSearch() throws Exception {
		when(kakaoLocalClient.findAddress("문래역")).thenReturn(Optional.empty());
		when(kakaoLocalClient.findPlace("문래역"))
				.thenReturn(Optional.of(place("문래역 2호선", 37.5180, 126.8947)));

		geocode("문래역")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lat").value(37.5180))
				.andExpect(jsonPath("$.lng").value(126.8947))
				.andExpect(jsonPath("$.label").value("문래역 2호선"));
	}

	@Test
	void unknownQueryIs400() throws Exception {
		when(kakaoLocalClient.findAddress(any())).thenReturn(Optional.empty());
		when(kakaoLocalClient.findPlace(any())).thenReturn(Optional.empty());

		geocode("없는곳")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("주소나 장소를 찾을 수 없습니다."));
	}

	@Test
	void blankQueryIs400WithFieldError() throws Exception {
		geocode("")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("query"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("주소나 장소명을 입력해 주세요."));
	}

	@Test
	void kakaoDownIs503() throws Exception {
		when(kakaoLocalClient.findAddress(any())).thenThrow(new KakaoApiException("카카오 로컬 API 호출 실패", null));

		geocode("문래역")
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("EXTERNAL_API_UNAVAILABLE"));
	}

}

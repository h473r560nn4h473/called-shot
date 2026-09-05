package com.calledshot.location;

import java.util.Optional;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.kakao.KakaoApiException;
import com.calledshot.kakao.KakaoLocalClient;
import com.calledshot.kakao.KakaoPlace;
import com.calledshot.kakao.KakaoProperties;
import com.calledshot.location.dto.GeocodeResponse;

/** 위치 권한이 없을 때 사용자가 입력한 주소나 장소 이름을 좌표로 바꾼다. */
@Service
@RequiredArgsConstructor
public class GeocodeService {

	private final KakaoProperties kakaoProperties;
	private final KakaoLocalClient kakaoLocalClient;

	/** 주소로 먼저 찾고 없으면 장소 이름으로 찾는다. */
	public GeocodeResponse geocode(String query) {
		if (!kakaoProperties.enabled()) {
			throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE);
		}
		try {
			Optional<GeoPoint> address = kakaoLocalClient.findAddress(query);
			if (address.isPresent()) {
				return new GeocodeResponse(address.get().lat(), address.get().lng(), query);
			}
			KakaoPlace place = kakaoLocalClient.findPlace(query)
					.orElseThrow(() -> new BusinessException(ErrorCode.ADDRESS_NOT_FOUND));
			return new GeocodeResponse(place.lat(), place.lng(), place.name());
		}
		catch (KakaoApiException e) {
			throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE);
		}
	}

}

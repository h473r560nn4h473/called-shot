package com.calledshot.location;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.kakao.KakaoApiException;
import com.calledshot.kakao.KakaoLocalClient;
import com.calledshot.kakao.KakaoProperties;
import com.calledshot.location.dto.GeocodeResponse;

/** 위치 권한이 없을 때 우편번호 창에서 고른 주소를 좌표로 바꾼다. */
@Service
@RequiredArgsConstructor
public class GeocodeService {

	private final KakaoProperties kakaoProperties;
	private final KakaoLocalClient kakaoLocalClient;

	/** 우편번호 창에서 고른 도로명 주소를 좌표로 바꾼다. 주소로 찾지 못하면 다른 검색으로 넘기지 않는다. */
	public GeocodeResponse geocode(String address) {
		if (!kakaoProperties.enabled()) {
			throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE);
		}
		try {
			GeoPoint point = kakaoLocalClient.findAddress(address)
					.orElseThrow(() -> new BusinessException(ErrorCode.ADDRESS_NOT_FOUND));
			return new GeocodeResponse(point.lat(), point.lng(), address);
		}
		catch (KakaoApiException e) {
			throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE);
		}
	}

}

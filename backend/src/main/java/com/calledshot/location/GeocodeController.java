package com.calledshot.location;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.location.dto.GeocodeResponse;

/**
 * 파라미터에 붙인 검증은 스프링 MVC가 직접 처리한다(HandlerMethodValidationException).
 * 클래스에 @Validated를 붙이면 다른 방식(AOP)으로 검증되어 예외 종류가 달라지므로 붙이지 않는다.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/geocode")
public class GeocodeController {

	private final GeocodeService geocodeService;

	@GetMapping
	public GeocodeResponse geocode(
			@RequestParam
			@NotBlank(message = "주소나 장소명을 입력해 주세요.")
			@Size(max = 100, message = "100자 이하로 입력해 주세요.")
			String query) {
		return geocodeService.geocode(query);
	}

}

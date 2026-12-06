package com.calledshot.global.error;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.server.ResponseStatusException;

/** GlobalExceptionHandler 검증용 테스트 전용 컨트롤러. */
@RestController
@RequestMapping("/api/test")
class ErrorTestController {

	record SampleRequest(@NotBlank(message = "이름을 입력해 주세요.") String name) {
	}

	@GetMapping("/business")
	void business() {
		throw new BusinessException(ErrorCode.NOT_FOUND, "가게를 찾을 수 없습니다.");
	}

	@GetMapping("/param")
	int param(@RequestParam int size) {
		return size;
	}

	@PostMapping("/json")
	Map<String, Object> json(@RequestBody Map<String, Object> body) {
		return body;
	}

	@GetMapping("/status")
	void status() {
		throw new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

	@GetMapping("/header")
	String header(@RequestHeader("X-Test") String value) {
		return value;
	}

	@PostMapping("/validate")
	void validate(@Valid @RequestBody SampleRequest request) {
	}

	@GetMapping("/min")
	int min(@RequestParam @Min(value = 1, message = "1 이상이어야 합니다.") int size) {
		return size;
	}

	@GetMapping("/multipart")
	void multipart() {
		throw new MultipartException("Failed to parse multipart servlet request");
	}

	@GetMapping("/boom")
	void boom() {
		throw new IllegalStateException("secret detail");
	}

}

package com.calledshot.global.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

// 에러 응답 형식만 보는 테스트라 보안 필터는 끈다. OAuth2 클라이언트 자동 설정은 슬라이스에 없는 HttpSecurity 를 찾으므로 뺀다.
@WebMvcTest(controllers = ErrorTestController.class, excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class GlobalExceptionHandlerTest {

	@Autowired
	MockMvc mockMvc;

	@Test
	void businessExceptionUsesItsCodeAndMessage() throws Exception {
		mockMvc.perform(get("/api/test/business"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("가게를 찾을 수 없습니다."))
				.andExpect(jsonPath("$.fieldErrors").isArray())
				.andExpect(jsonPath("$.fieldErrors", empty()));
	}

	@Test
	void malformedJsonIsInvalidInput() throws Exception {
		mockMvc.perform(post("/api/test/json")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void wrongParamTypeIsInvalidInput() throws Exception {
		mockMvc.perform(get("/api/test/param").param("size", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void missingParamIsInvalidInput() throws Exception {
		mockMvc.perform(get("/api/test/param"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void unknownPathIsJsonNotFound() throws Exception {
		mockMvc.perform(get("/api/nope"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void wrongMethodIsMethodNotAllowed() throws Exception {
		mockMvc.perform(delete("/api/test/business"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
	}

	@Test
	void unsupportedContentTypeIsClientError() throws Exception {
		mockMvc.perform(post("/api/test/json")
						.contentType(MediaType.TEXT_PLAIN)
						.content("name"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
	}

	@Test
	void responseStatusExceptionKeepsItsStatus() throws Exception {
		mockMvc.perform(get("/api/test/status"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void missingHeaderIsInvalidInput() throws Exception {
		mockMvc.perform(get("/api/test/header"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void beanValidationFailureListsFieldErrors() throws Exception {
		mockMvc.perform(post("/api/test/validate")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("이름을 입력해 주세요."));
	}

	@Test
	void requestParamValidationListsFieldErrors() throws Exception {
		mockMvc.perform(get("/api/test/min").param("size", "0"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("size"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("1 이상이어야 합니다."));
	}

	@Test
	void unexpectedExceptionHidesDetails() throws Exception {
		mockMvc.perform(get("/api/test/boom"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.message").value("서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."))
				.andExpect(content().string(not(containsString("secret detail"))));
	}

	@Test
	void brokenMultipartBodyIsInvalidInput() throws Exception {
		mockMvc.perform(get("/api/test/multipart"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

}

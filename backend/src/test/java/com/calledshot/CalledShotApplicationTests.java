package com.calledshot;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.calledshot.support.IntegrationTest;

class CalledShotApplicationTests extends IntegrationTest {

	@Test
	void healthIsUpUnderApiPrefix() throws Exception {
		mockMvc.perform(get("/api/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void unknownApiPathWithoutLoginIs401Json() throws Exception {
		mockMvc.perform(get("/api/nope"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void openApiDocsServedUnderApiPrefix() throws Exception {
		mockMvc.perform(get("/api/docs"))
				.andExpect(status().isOk());
	}

}

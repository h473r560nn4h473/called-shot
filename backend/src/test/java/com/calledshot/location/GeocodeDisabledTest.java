package com.calledshot.location;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.calledshot.support.IntegrationTest;

/** 주소→좌표는 카카오 없이 대신할 데이터가 없으므로 키가 없으면 503으로 알린다. */
class GeocodeDisabledTest extends IntegrationTest {

	@Test
	void geocodeWithoutKeyIs503() throws Exception {
		mockMvc.perform(get("/api/geocode").param("query", "문래역"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("EXTERNAL_API_UNAVAILABLE"));
	}

}

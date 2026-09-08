package com.calledshot.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ErrorCodeTest {

	@Test
	void fromStatusPicksGeneralCodeFirst() {
		assertThat(ErrorCode.fromStatus(HttpStatus.BAD_REQUEST)).isEqualTo(ErrorCode.INVALID_INPUT);
		assertThat(ErrorCode.fromStatus(HttpStatus.UNAUTHORIZED)).isEqualTo(ErrorCode.UNAUTHORIZED);
		assertThat(ErrorCode.fromStatus(HttpStatus.FORBIDDEN)).isEqualTo(ErrorCode.FORBIDDEN);
		assertThat(ErrorCode.fromStatus(HttpStatus.NOT_FOUND)).isEqualTo(ErrorCode.NOT_FOUND);
		assertThat(ErrorCode.fromStatus(HttpStatus.CONFLICT)).isEqualTo(ErrorCode.CONFLICT);
	}

}

package com.calledshot.publicdata;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class ImportRunnerTest {

	private static final String BASE_URL = "https://apis.data.go.kr/B553077/api/open/sdsc2";

	private StoreImporter importer;
	private ImportRunner.ExitHandler exitHandler;

	@BeforeEach
	void setUp() {
		importer = mock(StoreImporter.class);
		exitHandler = mock(ImportRunner.ExitHandler.class);
		when(importer.run(any(), anyBoolean())).thenReturn(new ImportSummary(1, 0, 0, 0, List.of()));
	}

	private void run(String key, String... args) {
		new ImportRunner(importer, new PublicDataProperties(BASE_URL, key), exitHandler)
				.run(new DefaultApplicationArguments(args));
	}

	@Test
	void doesNothingWithoutOption() {
		run("key");

		verifyNoInteractions(importer, exitHandler);
	}

	@Test
	void allImportsEveryProvince() {
		run("key", "--calledshot.import-stores=all");

		verify(importer).run(Provinces.ALL, false);
		verify(exitHandler).exit(0);
	}

	@Test
	void listedProvincesOnlyAndResume() {
		run("key", "--calledshot.import-stores=11,26", "--calledshot.import-resume");

		verify(importer).run(List.of("11", "26"), true);
		verify(exitHandler).exit(0);
	}

	@Test
	void readsCalledShotOptions() {
		run("key", "--calledshot.import-stores=36", "--calledshot.import-resume");

		verify(importer).run(List.of("36"), true);
		verify(exitHandler).exit(0);
	}

	@Test
	void failedProvinceExitsWithOne() {
		when(importer.run(any(), anyBoolean())).thenReturn(new ImportSummary(0, 0, 0, 0, List.of("11")));

		run("key", "--calledshot.import-stores=11");

		verify(exitHandler).exit(1);
	}

	@Test
	void rejectedKeyExitsWithTwo() {
		when(importer.run(any(), anyBoolean())).thenThrow(new PublicDataApiException("거절", null, false));

		run("key", "--calledshot.import-stores=11");

		verify(exitHandler).exit(2);
	}

	@Test
	void missingKeyExitsWithTwo() {
		run(" ", "--calledshot.import-stores=all");

		verify(importer, never()).run(any(), anyBoolean());
		verify(exitHandler).exit(2);
	}

	@Test
	void unknownProvinceExitsWithTwo() {
		run("key", "--calledshot.import-stores=11,99");

		verify(importer, never()).run(any(), anyBoolean());
		verify(exitHandler).exit(2);
	}

}

package com.calledshot.publicdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.calledshot.support.IntegrationTest;

class StoreImporterTest extends IntegrationTest {

	@MockitoBean
	PublicDataClient publicDataClient;

	@MockitoBean
	Sleeper sleeper;

	@Autowired
	StoreImporter storeImporter;

	@BeforeEach
	void emptyByDefault() {
		when(publicDataClient.fetch(any(), any(), anyInt())).thenReturn(page(1, 0));
	}

	private static StoreRow row(String id, String name, String branch, String middle, String small, Double lat) {
		String large = small.startsWith("G") ? "G2" : "I2";
		return new StoreRow(id, name, branch, large, middle, small, "음식 › 한식 › 백반/한정식", "서울 중구 태평로1가 31",
				"서울 중구 세종대로 110", lat, lat == null ? null : 126.9779);
	}

	private static StoreRow korean(String id, String name) {
		return row(id, name, null, "I201", "I20101", 37.5663);
	}

	private static StorePage page(int pageNo, int total, StoreRow... rows) {
		return new StorePage(List.of(rows), pageNo, total, "202609");
	}

	private Map<String, Object> restaurant(String sourceId) {
		return jdbc.queryForMap("SELECT * FROM restaurant WHERE source = 'PUBLIC_DATA' AND source_id = ?", sourceId);
	}

	private Map<String, Object> progress(String province, StoreKind kind) {
		return jdbc.queryForMap("SELECT * FROM public_data_import WHERE province_code = ? AND kind = ?", province,
				kind.name());
	}

	@Test
	void importInsertsMappedRows() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 2,
				korean("A1", "한옥집"),
				row("A2", "별다방", "시청점", "I212", "I21201", 37.5664)));
		when(publicDataClient.fetch("11", StoreKind.CONVENIENCE, 1)).thenReturn(page(1, 1,
				row("A3", "편의점", null, "G204", "G20405", 37.5665)));

		ImportSummary summary = storeImporter.run(List.of("11"), false);

		assertThat(summary.inserted()).isEqualTo(3);
		assertThat(summary.updated()).isZero();
		assertThat(summary.failedProvinces()).isEmpty();
		assertThat(restaurant("A1")).containsEntry("food_group", "KOREAN").containsEntry("name", "한옥집");
		assertThat(restaurant("A2")).containsEntry("food_group", "CAFE").containsEntry("name", "별다방 시청점");
		assertThat(restaurant("A3")).containsEntry("food_group", "CONVENIENCE");
		assertThat(restaurant("A1").get("category_name")).isEqualTo("음식 › 한식 › 백반/한정식");
		assertThat(restaurant("A1").get("road_address")).isEqualTo("서울 중구 세종대로 110");
		assertThat(progress("11", StoreKind.FOOD)).containsEntry("status", "DONE").containsEntry("last_page", 1)
				.containsEntry("inserted", 2);
	}

	@Test
	void rowsWithoutCoordinatesOrNameAreSkipped() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 4,
				korean("B1", "좌표 있음"),
				row("B2", "좌표 없음", null, "I201", "I20101", null),
				korean("B3", null),
				row("B4", "다른 소매", null, "G204", "G20404", 37.5663)));

		ImportSummary summary = storeImporter.run(List.of("11"), false);

		assertThat(summary.inserted()).isEqualTo(1);
		assertThat(summary.skipped()).isEqualTo(3);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM restaurant WHERE source_id LIKE 'B%'", Integer.class))
				.isEqualTo(1);
	}

	@Test
	void reimportIsIdempotent() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 2,
				korean("C1", "국밥집"), korean("C2", "백반집")));

		storeImporter.run(List.of("11"), false);
		ImportSummary second = storeImporter.run(List.of("11"), false);

		assertThat(second.inserted()).isZero();
		assertThat(second.updated()).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM restaurant WHERE source_id LIKE 'C%'", Integer.class))
				.isEqualTo(2);
		assertThat(restaurant("C1")).containsEntry("name", "국밥집");
	}

	@Test
	void reimportKeepsHiddenAndMemberEdits() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 3,
				korean("D1", "폐업한 집"), korean("D2", "옛 이름"), korean("D3", "그냥 집")));
		storeImporter.run(List.of("11"), false);
		jdbc.update("UPDATE restaurant SET hidden = TRUE, hidden_reason = '폐업' WHERE source_id = 'D1'");
		jdbc.update("UPDATE restaurant SET name = '회원이 고친 이름', food_group = 'SNACK', updated_by_member = TRUE "
				+ "WHERE source_id = 'D2'");

		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 3,
				korean("D1", "폐업한 집"), korean("D2", "공공데이터 새 이름"), korean("D3", "새 이름")));
		storeImporter.run(List.of("11"), false);

		assertThat(restaurant("D1")).containsEntry("hidden", true).containsEntry("hidden_reason", "폐업");
		assertThat(restaurant("D2")).containsEntry("name", "회원이 고친 이름").containsEntry("food_group", "SNACK");
		assertThat(restaurant("D3")).containsEntry("name", "새 이름");
	}

	@Test
	void duplicateRowsInOnePageAreSavedOnce() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 2,
				korean("K1", "옛 이름"), korean("K1", "새 이름")));

		ImportSummary summary = storeImporter.run(List.of("11"), false);

		assertThat(summary.inserted()).isEqualTo(1);
		assertThat(summary.skipped()).isEqualTo(1);
		assertThat(restaurant("K1")).containsEntry("name", "새 이름");
	}

	@Test
	void unknownFoodCodeCountsAsFallback() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 1,
				row("E1", "새 업종", null, "I299", "I29999", 37.5663)));

		ImportSummary summary = storeImporter.run(List.of("11"), false);

		assertThat(summary.fallback()).isEqualTo(1);
		assertThat(restaurant("E1")).containsEntry("food_group", "ETC");
	}

	@Test
	void failedProvinceIsRecordedAndOthersContinue() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenThrow(new PublicDataApiException("실패", null));
		when(publicDataClient.fetch("26", StoreKind.FOOD, 1)).thenReturn(page(1, 1, korean("F1", "부산 국밥")));

		ImportSummary summary = storeImporter.run(List.of("11", "26"), false);

		assertThat(summary.failedProvinces()).containsExactly("11");
		assertThat(summary.inserted()).isEqualTo(1);
		assertThat(progress("11", StoreKind.FOOD)).containsEntry("status", "FAILED");
		assertThat(progress("11", StoreKind.CONVENIENCE)).containsEntry("status", "DONE");
		// 처음 한 번 + 1초·2초·4초 쉬고 세 번 더
		verify(publicDataClient, times(4)).fetch("11", StoreKind.FOOD, 1);
		verify(sleeper, times(3)).sleep(any());
	}

	@Test
	void rejectedKeyStopsTheRunWithoutRetrying() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1))
				.thenThrow(new PublicDataApiException("거절", null, false));

		assertThatThrownBy(() -> storeImporter.run(List.of("11", "26"), false))
				.isInstanceOf(PublicDataApiException.class);

		verify(publicDataClient, times(1)).fetch("11", StoreKind.FOOD, 1);
		verify(publicDataClient, never()).fetch(eq("26"), any(), anyInt());
		verify(sleeper, never()).sleep(any());
		assertThat(progress("11", StoreKind.FOOD)).containsEntry("status", "FAILED");
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	void emptyFirstPageIsWarned(CapturedOutput output) {
		storeImporter.run(List.of("11"), false);

		assertThat(output).contains("받은 가게가 없음");
	}

	@Test
	void retrySucceedsWithinLimit() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1))
				.thenThrow(new PublicDataApiException("실패", null))
				.thenReturn(page(1, 1, korean("G1", "다시 받은 집")));

		ImportSummary summary = storeImporter.run(List.of("11"), false);

		assertThat(summary.failedProvinces()).isEmpty();
		assertThat(summary.inserted()).isEqualTo(1);
	}

	@Test
	void resumeContinuesFromLastPage() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 2500, korean("H1", "1쪽 집")));
		when(publicDataClient.fetch("11", StoreKind.FOOD, 2)).thenThrow(new PublicDataApiException("실패", null));
		storeImporter.run(List.of("11"), false);
		assertThat(progress("11", StoreKind.FOOD)).containsEntry("status", "FAILED").containsEntry("last_page", 1);

		// 예외를 던지게 해 둔 호출은 when(...) 안에서 다시 부르면 예외가 나므로 doReturn 으로 바꾼다.
		doReturn(page(2, 2500, korean("H2", "2쪽 집"))).when(publicDataClient).fetch("11", StoreKind.FOOD, 2);
		when(publicDataClient.fetch("11", StoreKind.FOOD, 3)).thenReturn(page(3, 2500, korean("H3", "3쪽 집")));
		ImportSummary resumed = storeImporter.run(List.of("11"), true);

		assertThat(resumed.inserted()).isEqualTo(2);
		assertThat(resumed.failedProvinces()).isEmpty();
		verify(publicDataClient, times(1)).fetch("11", StoreKind.FOOD, 1);
		// 이미 끝난 편의점은 다시 받지 않는다.
		verify(publicDataClient, times(1)).fetch(eq("11"), eq(StoreKind.CONVENIENCE), anyInt());
		assertThat(progress("11", StoreKind.FOOD)).containsEntry("status", "DONE").containsEntry("last_page", 3)
				.containsEntry("inserted", 3);
	}

	@Test
	void freshRunIgnoresOldProgress() {
		when(publicDataClient.fetch("11", StoreKind.FOOD, 1)).thenReturn(page(1, 1, korean("J1", "국밥집")));
		storeImporter.run(List.of("11"), false);

		storeImporter.run(List.of("11"), false);

		verify(publicDataClient, times(2)).fetch("11", StoreKind.FOOD, 1);
		verify(publicDataClient, never()).fetch("11", StoreKind.FOOD, 2);
	}

}

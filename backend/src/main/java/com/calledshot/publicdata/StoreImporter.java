package com.calledshot.publicdata;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.calledshot.publicdata.ImportProgressStore.Counts;
import com.calledshot.publicdata.ImportProgressStore.Progress;
import com.calledshot.publicdata.ImportProgressStore.Status;
import com.calledshot.restaurant.FoodGroupMapper;

/**
 * 상가정보를 시·도와 업종 묶음(음식·편의점)별로 쪽마다 받아 restaurant 표에 넣거나 고친다.
 * 한 쪽을 저장하는 일과 진행 기록(last_page)을 올리는 일은 한 트랜잭션이라 끊겨도 저장한 쪽 다음부터 이어 받을 수 있다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoreImporter {

	// 첫 호출이 실패하면 이만큼씩 쉬고 다시 부른다.
	private static final List<Duration> RETRY_WAITS = List.of(Duration.ofSeconds(1), Duration.ofSeconds(2),
			Duration.ofSeconds(4));

	/*
	 * 숨김(폐업 등)은 건드리지 않는다. 회원 제보로 고친 가게(updated_by_member)는 이름·종류·업종·주소·좌표를 그대로 둔다.
	 * MariaDB 는 앞의 대입 결과를 뒤에서 읽지만 여기서 조건으로 쓰는 updated_by_member 는 바꾸지 않으므로 순서와 상관없다.
	 */
	private static final String UPSERT = """
			INSERT INTO restaurant (source, source_id, name, food_group, category_name, address, road_address, lat, lng,
			                        hidden, updated_by_member, created_at, updated_at)
			VALUES ('PUBLIC_DATA', ?, ?, ?, ?, ?, ?, ?, ?, FALSE, FALSE, ?, ?)
			ON DUPLICATE KEY UPDATE
			    name = IF(updated_by_member, name, VALUES(name)),
			    food_group = IF(updated_by_member, food_group, VALUES(food_group)),
			    category_name = IF(updated_by_member, category_name, VALUES(category_name)),
			    address = IF(updated_by_member, address, VALUES(address)),
			    road_address = IF(updated_by_member, road_address, VALUES(road_address)),
			    lat = IF(updated_by_member, lat, VALUES(lat)),
			    lng = IF(updated_by_member, lng, VALUES(lng)),
			    updated_at = VALUES(updated_at)
			""";

	private final PublicDataClient client;
	private final ImportProgressStore progressStore;
	private final NamedParameterJdbcTemplate namedJdbc;
	private final TransactionTemplate transactionTemplate;
	private final Sleeper sleeper;
	private final Clock clock;

	/**
	 * resume 이면 끝난 묶음은 건너뛰고 끊긴 묶음은 마지막으로 저장한 쪽 다음부터 받는다.
	 * 다시 불러도 소용없는 오류(인증키 거절 등)면 PublicDataApiException 을 그대로 던진다.
	 */
	public ImportSummary run(Collection<String> provinceCodes, boolean resume) {
		Counts total = Counts.ZERO;
		Set<String> failed = new LinkedHashSet<>();
		for (String provinceCode : provinceCodes) {
			for (StoreKind kind : StoreKind.values()) {
				Optional<Counts> counts = importOne(provinceCode, kind, resume);
				if (counts.isPresent()) {
					total = total.plus(counts.get());
				}
				else {
					failed.add(provinceCode);
				}
			}
		}
		return new ImportSummary(total.inserted(), total.updated(), total.skipped(), total.fallback(),
				List.copyOf(failed));
	}

	/** 이번 실행에서 센 건수. 끝내 받지 못하면 빈 값(그사이 저장한 쪽은 남는다). */
	private Optional<Counts> importOne(String provinceCode, StoreKind kind, boolean resume) {
		Optional<Progress> previous = resume ? progressStore.find(provinceCode, kind) : Optional.empty();
		if (previous.isPresent() && previous.get().status() == Status.DONE) {
			return Optional.of(Counts.ZERO);
		}
		int pageNo;
		if (previous.isPresent()) {
			progressStore.resume(provinceCode, kind);
			pageNo = previous.get().lastPage() + 1;
		}
		else {
			progressStore.start(provinceCode, kind, LocalDateTime.now(clock));
			pageNo = 1;
		}
		Counts counts = Counts.ZERO;
		while (true) {
			StorePage page;
			try {
				page = fetchWithRetry(provinceCode, kind, pageNo);
			}
			catch (PublicDataApiException e) {
				log.warn("가게 가져오기 실패: 시도 {} {} {}쪽", provinceCode, kind, pageNo);
				progressStore.finish(provinceCode, kind, Status.FAILED, LocalDateTime.now(clock));
				// 인증키 거절·사용 한도처럼 다른 시·도도 똑같이 실패할 오류면 여기서 멈춘다.
				if (!e.retryable()) {
					throw e;
				}
				return Optional.empty();
			}
			int savedPage = pageNo;
			Counts pageCounts = transactionTemplate.execute(status -> {
				Counts saved = save(page.rows());
				progressStore.pageDone(provinceCode, kind, savedPage, saved);
				return saved;
			});
			counts = counts.plus(pageCounts);
			if (page.rows().isEmpty() && pageNo == 1) {
				log.warn("가게 가져오기: 시도 {} {} 에서 받은 가게가 없음(시도코드나 업종 거르기가 바뀌었는지 확인)", provinceCode, kind);
			}
			if (page.rows().isEmpty() || (long) pageNo * PublicDataClient.PAGE_SIZE >= page.totalCount()) {
				break;
			}
			pageNo++;
		}
		progressStore.finish(provinceCode, kind, Status.DONE, LocalDateTime.now(clock));
		log.info("가게 가져오기 끝: 시도 {} {} 넣음 {} 바꿈 {} 버림 {} 기타로 분류 {}", provinceCode, kind, counts.inserted(),
				counts.updated(), counts.skipped(), counts.fallback());
		return Optional.of(counts);
	}

	private StorePage fetchWithRetry(String provinceCode, StoreKind kind, int pageNo) {
		for (int attempt = 0; ; attempt++) {
			try {
				return client.fetch(provinceCode, kind, pageNo);
			}
			catch (PublicDataApiException e) {
				if (!e.retryable() || attempt == RETRY_WAITS.size()) {
					throw e;
				}
				sleeper.sleep(RETRY_WAITS.get(attempt));
			}
		}
	}

	/** 같은 쪽에 같은 상가업소번호가 두 번 오면 뒤의 것만 저장하고 앞의 것은 버린 것으로 센다. */
	private Counts save(List<StoreRow> rows) {
		Map<String, Object[]> batch = new LinkedHashMap<>();
		int skipped = 0;
		int fallback = 0;
		Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
		for (StoreRow row : rows) {
			Optional<FoodGroupMapper.Mapping> mapping = FoodGroupMapper.of(row.largeCode(), row.middleCode(),
					row.smallCode());
			if (row.sourceId() == null || row.name() == null || row.lat() == null || row.lng() == null
					|| mapping.isEmpty()) {
				skipped++;
				continue;
			}
			if (mapping.get().fallback()) {
				fallback++;
			}
			Object[] previous = batch.put(row.sourceId(), new Object[] {
					row.sourceId(),
					cut(row.fullName(), 100),
					mapping.get().group().name(),
					cut(row.categoryName(), 100),
					cut(row.address(), 200),
					cut(row.roadAddress(), 200),
					toCoordinate(row.lat()),
					toCoordinate(row.lng()),
					now,
					now});
			if (previous != null) {
				skipped++;
			}
		}
		if (batch.isEmpty()) {
			return new Counts(0, 0, skipped, fallback);
		}
		int existing = countExisting(batch.keySet());
		namedJdbc.getJdbcTemplate().batchUpdate(UPSERT, new ArrayList<>(batch.values()));
		return new Counts(batch.size() - existing, existing, skipped, fallback);
	}

	// 넣음·바꿈을 나눠 세려고 저장 전에 이미 있는 가게 수를 센다.
	private int countExisting(Collection<String> sourceIds) {
		Integer count = namedJdbc.queryForObject(
				"SELECT COUNT(*) FROM restaurant WHERE source = 'PUBLIC_DATA' AND source_id IN (:ids)",
				new MapSqlParameterSource("ids", sourceIds), Integer.class);
		return count == null ? 0 : count;
	}

	private static BigDecimal toCoordinate(double value) {
		return BigDecimal.valueOf(value).setScale(7, RoundingMode.HALF_UP);
	}

	private static String cut(String value, int maxLength) {
		return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
	}

}

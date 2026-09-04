package com.calledshot.publicdata;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** public_data_import 표를 읽고 쓴다. 쪽마다 가게 저장과 같은 트랜잭션에서 last_page 를 올린다. */
@Component
@RequiredArgsConstructor
class ImportProgressStore {

	enum Status {
		RUNNING, DONE, FAILED
	}

	record Progress(int lastPage, Status status) {
	}

	/** 한 쪽(또는 한 번의 실행)에서 센 건수. */
	record Counts(int inserted, int updated, int skipped, int fallback) {

		static final Counts ZERO = new Counts(0, 0, 0, 0);

		Counts plus(Counts other) {
			return new Counts(inserted + other.inserted, updated + other.updated, skipped + other.skipped,
					fallback + other.fallback);
		}

	}

	private final JdbcTemplate jdbc;

	Optional<Progress> find(String provinceCode, StoreKind kind) {
		return jdbc.query("SELECT last_page, status FROM public_data_import WHERE province_code = ? AND kind = ?",
				(rs, rowNum) -> new Progress(rs.getInt("last_page"), Status.valueOf(rs.getString("status"))),
				provinceCode, kind.name()).stream().findFirst();
	}

	/** 처음부터 다시 받는다. 지난 기록은 지운다. */
	void start(String provinceCode, StoreKind kind, LocalDateTime now) {
		jdbc.update("""
				INSERT INTO public_data_import (province_code, kind, last_page, status, inserted, updated, skipped,
				                                fallback, started_at, finished_at)
				VALUES (?, ?, 0, 'RUNNING', 0, 0, 0, 0, ?, NULL)
				ON DUPLICATE KEY UPDATE last_page = 0, status = 'RUNNING', inserted = 0, updated = 0, skipped = 0,
				                        fallback = 0, started_at = VALUES(started_at), finished_at = NULL
				""", provinceCode, kind.name(), Timestamp.valueOf(now));
	}

	/** 끊긴 자리부터 이어 받는다. 건수와 last_page 는 그대로 둔다. */
	void resume(String provinceCode, StoreKind kind) {
		jdbc.update("UPDATE public_data_import SET status = 'RUNNING', finished_at = NULL "
				+ "WHERE province_code = ? AND kind = ?", provinceCode, kind.name());
	}

	void pageDone(String provinceCode, StoreKind kind, int pageNo, Counts counts) {
		jdbc.update("""
				UPDATE public_data_import
				SET last_page = ?, inserted = inserted + ?, updated = updated + ?, skipped = skipped + ?,
				    fallback = fallback + ?
				WHERE province_code = ? AND kind = ?
				""", pageNo, counts.inserted(), counts.updated(), counts.skipped(), counts.fallback(), provinceCode,
				kind.name());
	}

	void finish(String provinceCode, StoreKind kind, Status status, LocalDateTime now) {
		jdbc.update("UPDATE public_data_import SET status = ?, finished_at = ? WHERE province_code = ? AND kind = ?",
				status.name(), Timestamp.valueOf(now), provinceCode, kind.name());
	}

}

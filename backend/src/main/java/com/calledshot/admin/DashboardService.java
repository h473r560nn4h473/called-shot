package com.calledshot.admin;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.EntityManager;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.dto.DashboardResponse;
import com.calledshot.admin.dto.DashboardResponse.DailyCount;
import com.calledshot.admin.dto.DashboardResponse.TopMenu;
import com.calledshot.admin.dto.DashboardResponse.TopRestaurant;
import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.report.ReportStatus;

/**
 * 관리자 대시보드 집계. 날짜는 서비스 시계(서울) 기준이다. 저장된 시각도 같은 시계로 기록돼 날짜 경계가 맞는다.
 * 여러 테이블을 가로지르는 읽기 전용 집계라 리포지토리 대신 JPQL 을 직접 쓴다.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

	private static final Set<Integer> ALLOWED_DAYS = Set.of(7, 30);
	private static final int TOP_SIZE = 10;

	private final EntityManager entityManager;
	private final Clock clock;

	@Transactional(readOnly = true)
	public DashboardResponse summary(int days) {
		if (!ALLOWED_DAYS.contains(days)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "기간은 7일 또는 30일입니다.");
		}
		LocalDate today = LocalDateTime.now(clock).toLocalDate();
		LocalDate firstDay = today.minusDays(days - 1L);
		LocalDateTime from = firstDay.atStartOfDay();
		LocalDateTime to = today.plusDays(1).atStartOfDay();
		return new DashboardResponse(days,
				daily("SELECT cast(u.createdAt as LocalDate), COUNT(u) FROM User u"
						+ " WHERE u.createdAt >= :from AND u.createdAt < :to GROUP BY cast(u.createdAt as LocalDate)",
						from, to, firstDay, days),
				daily("SELECT cast(p.createdAt as LocalDate), COUNT(p) FROM PickLog p"
						+ " WHERE p.createdAt >= :from AND p.createdAt < :to GROUP BY cast(p.createdAt as LocalDate)",
						from, to, firstDay, days),
				topRestaurants(from, to),
				topMenus(from, to),
				count("SELECT COUNT(r) FROM Review r WHERE r.status = :status AND r.deletedAt IS NULL",
						"status", ApprovalStatus.PENDING),
				count("SELECT COUNT(*) FROM (SELECT r.targetType AS targetType, r.targetId AS targetId FROM Report r"
						+ " WHERE r.status = :status GROUP BY r.targetType, r.targetId)", "status", ReportStatus.PENDING),
				count("SELECT COUNT(r) FROM Review r WHERE r.status = :status AND r.hidden = false"
						+ " AND r.deletedAt IS NULL", "status", ApprovalStatus.APPROVED),
				count("SELECT COUNT(p) FROM Post p WHERE p.hidden = false AND p.deletedAt IS NULL", null, null));
	}

	/** 날짜별 건수. 건수가 없는 날도 0으로 채워 firstDay 부터 days 일을 돌려준다. */
	private List<DailyCount> daily(String jpql, LocalDateTime from, LocalDateTime to, LocalDate firstDay, int days) {
		Map<LocalDate, Long> counts = new HashMap<>();
		for (Object[] row : entityManager.createQuery(jpql, Object[].class)
				.setParameter("from", from)
				.setParameter("to", to)
				.getResultList()) {
			counts.put((LocalDate) row[0], (Long) row[1]);
		}
		return firstDay.datesUntil(firstDay.plusDays(days))
				.map(date -> new DailyCount(date, counts.getOrDefault(date, 0L)))
				.toList();
	}

	private List<TopRestaurant> topRestaurants(LocalDateTime from, LocalDateTime to) {
		return entityManager.createQuery("SELECT r.id, r.name, COUNT(p) FROM PickLog p, Restaurant r"
						+ " WHERE r.id = p.restaurantId AND p.createdAt >= :from AND p.createdAt < :to"
						+ " GROUP BY r.id, r.name ORDER BY COUNT(p) DESC, r.id", Object[].class)
				.setParameter("from", from)
				.setParameter("to", to)
				.setMaxResults(TOP_SIZE)
				.getResultList().stream()
				.map(row -> new TopRestaurant((Long) row[0], (String) row[1], (Long) row[2]))
				.toList();
	}

	private List<TopMenu> topMenus(LocalDateTime from, LocalDateTime to) {
		return entityManager.createQuery("SELECT m.id, m.name, r.id, r.name, COUNT(p) FROM PickLog p, Menu m"
						+ " JOIN m.restaurant r WHERE m.id = p.menuId AND p.createdAt >= :from AND p.createdAt < :to"
						+ " GROUP BY m.id, m.name, r.id, r.name ORDER BY COUNT(p) DESC, m.id", Object[].class)
				.setParameter("from", from)
				.setParameter("to", to)
				.setMaxResults(TOP_SIZE)
				.getResultList().stream()
				.map(row -> new TopMenu((Long) row[0], (String) row[1], (Long) row[2], (String) row[3], (Long) row[4]))
				.toList();
	}

	private long count(String jpql, String parameter, Object value) {
		var query = entityManager.createQuery(jpql, Long.class);
		if (parameter != null) {
			query.setParameter(parameter, value);
		}
		return query.getSingleResult();
	}

}

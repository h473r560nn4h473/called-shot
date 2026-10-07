package com.calledshot.notification;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.calledshot.comment.Comment;
import com.calledshot.comment.CommentRepository;
import com.calledshot.comment.CommentTargetType;
import com.calledshot.menu.MenuRepository;
import com.calledshot.review.ReviewRepository;
import com.calledshot.storereport.StoreReportRepository;

import lombok.RequiredArgsConstructor;

/**
 * 알림마다 눌렀을 때 갈 곳을 정한다. 리뷰는 따로 보는 화면이 없어 리뷰가 달린 가게로 가고
 * 댓글은 댓글이 달린 리뷰(의 가게)·글로 가고 메뉴는 그 가게로 간다. 승인된 새 가게·정보 수정 제보는 그 가게로
 * 그 밖의 가게 제보 결과는 내 제보 목록으로 간다.
 * 리뷰·댓글·메뉴의 소속은 알림 한 쪽 분량을 종류마다 한 번에 모아 찾는다.
 */
@Component
@RequiredArgsConstructor
class NotificationDestinations {

	private final ReviewRepository reviewRepository;
	private final MenuRepository menuRepository;
	private final CommentRepository commentRepository;
	private final StoreReportRepository storeReportRepository;

	/** 알림 id → 갈 곳. 갈 곳이 없는 알림은 넣지 않는다. */
	Map<Long, NotificationDestination> resolve(List<Notification> notifications) {
		Map<Long, Comment> comments = commentRepository
				.findAllById(targetIds(notifications, NotificationTargetType.COMMENT))
				.stream()
				.collect(Collectors.toMap(Comment::getId, Function.identity()));
		Set<Long> reviewIds = new HashSet<>(targetIds(notifications, NotificationTargetType.REVIEW));
		comments.values().stream()
				.filter(c -> c.getTargetType() == CommentTargetType.REVIEW)
				.forEach(c -> reviewIds.add(c.getTargetId()));
		Map<Long, Long> restaurantOfReview = reviewIds.isEmpty() ? Map.of()
				: pairs(reviewRepository.findRestaurantIdsByIdIn(reviewIds));
		Set<Long> menuIds = targetIds(notifications, NotificationTargetType.MENU);
		Map<Long, Long> restaurantOfMenu = menuIds.isEmpty() ? Map.of()
				: pairs(menuRepository.findRestaurantIdsByIdIn(menuIds));

		Set<Long> storeReportIds = targetIds(notifications, NotificationTargetType.STORE_REPORT);
		Map<Long, Long> restaurantOfStoreReport = storeReportIds.isEmpty() ? Map.of()
				: pairs(storeReportRepository.findShownRestaurantIdsByIdIn(storeReportIds));

		Map<Long, NotificationDestination> destinations = new HashMap<>();
		for (Notification n : notifications) {
			NotificationDestination destination = switch (n.getType()) {
				case REVIEW_REJECTED -> NotificationDestination.myReviews();
				case MENU_APPROVED, MENU_REJECTED -> NotificationDestination.myMenuSubmissions();
				case STORE_REPORT_APPROVED -> restaurantOfStoreReport.containsKey(n.getTargetId())
						? NotificationDestination.restaurant(restaurantOfStoreReport.get(n.getTargetId()))
						: NotificationDestination.myStoreReports();
				case STORE_REPORT_REJECTED -> NotificationDestination.myStoreReports();
				// 숨김 처리된 대상은 신고한 사람이 볼 수 없다
				case REPORT_RESOLVED, ACCOUNT_SUSPENDED -> null;
				default -> switch (n.getTargetType()) {
					case POST -> NotificationDestination.post(n.getTargetId());
					case REVIEW -> NotificationDestination.restaurant(restaurantOfReview.get(n.getTargetId()));
					case COMMENT -> parentOf(comments.get(n.getTargetId()), restaurantOfReview);
					case MENU -> NotificationDestination.restaurant(restaurantOfMenu.get(n.getTargetId()));
					case MENU_SUBMISSION -> NotificationDestination.myMenuSubmissions();
					case STORE_REPORT -> NotificationDestination.myStoreReports();
					case ACCOUNT -> null;
				};
			};
			if (destination != null) {
				destinations.put(n.getId(), destination);
			}
		}
		return destinations;
	}

	private static NotificationDestination parentOf(Comment comment, Map<Long, Long> restaurantOfReview) {
		if (comment == null) {
			return null;
		}
		return comment.getTargetType() == CommentTargetType.POST
				? NotificationDestination.post(comment.getTargetId())
				: NotificationDestination.restaurant(restaurantOfReview.get(comment.getTargetId()));
	}

	private static Set<Long> targetIds(Collection<Notification> notifications, NotificationTargetType type) {
		return notifications.stream()
				.filter(n -> n.getTargetType() == type)
				.map(Notification::getTargetId)
				.collect(Collectors.toSet());
	}

	/** id 와 가게 id 로 된 행들을 id → 가게 id 로 */
	private static Map<Long, Long> pairs(List<Object[]> rows) {
		return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));
	}

}

package com.calledshot.notification;

/** 알림을 눌렀을 때 갈 화면. id 는 가게·글 id 이며 내 리뷰·내 메뉴 신청·내 가게 제보 목록이면 null 이다. */
public record NotificationDestination(Type type, Long id) {

	public enum Type {
		RESTAURANT,
		POST,
		MY_REVIEWS,
		MY_MENU_SUBMISSIONS,
		MY_STORE_REPORTS
	}

	static NotificationDestination restaurant(Long restaurantId) {
		return restaurantId == null ? null : new NotificationDestination(Type.RESTAURANT, restaurantId);
	}

	static NotificationDestination post(Long postId) {
		return new NotificationDestination(Type.POST, postId);
	}

	static NotificationDestination myReviews() {
		return new NotificationDestination(Type.MY_REVIEWS, null);
	}

	static NotificationDestination myMenuSubmissions() {
		return new NotificationDestination(Type.MY_MENU_SUBMISSIONS, null);
	}

	static NotificationDestination myStoreReports() {
		return new NotificationDestination(Type.MY_STORE_REPORTS, null);
	}

}

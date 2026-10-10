package com.calledshot.notification.dto;

import java.time.LocalDateTime;

import com.calledshot.notification.Notification;
import com.calledshot.notification.NotificationDestination;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.user.dto.AuthorResponse;

/**
 * message 는 보여 줄 때 만든다(행위자의 지금 닉네임). actor 는 관리자 처리 결과면 null.
 * destination 은 눌렀을 때 갈 화면(갈 곳이 없으면 null).
 */
public record NotificationResponse(
		Long id,
		NotificationType type,
		String message,
		NotificationTargetType targetType,
		Long targetId,
		AuthorResponse actor,
		NotificationDestination destination,
		boolean read,
		LocalDateTime createdAt) {

	public static NotificationResponse from(Notification notification, NotificationDestination destination) {
		return new NotificationResponse(notification.getId(), notification.getType(), messageOf(notification),
				notification.getTargetType(), notification.getTargetId(),
				notification.getActor() == null ? null : AuthorResponse.from(notification.getActor()),
				destination, notification.isRead(), notification.getCreatedAt());
	}

	private static String messageOf(Notification notification) {
		String actor = notification.getActor() == null ? null : AuthorResponse.nicknameOf(notification.getActor());
		String target = notification.getTargetType().label();
		return switch (notification.getType()) {
			case COMMENT -> actor + "님이 회원님의 " + target + "에 답신을 남겼어요.";
			case REPLY -> actor + "님이 회원님의 답신에 답신을 남겼어요.";
			case MENTION -> actor + "님이 답신에서 회원님을 언급했어요.";
			case REVIEW_APPROVED -> "후기가 승인돼 공개됐어요.";
			case REVIEW_REJECTED -> "후기가 반려됐어요. 내 후기에서 사유를 확인해 주세요.";
			case MENU_APPROVED -> "품목 등록 신청이 승인됐어요.";
			case MENU_REJECTED -> "품목 등록 신청이 반려됐어요. 사유를 확인해 주세요.";
			case REPORT_RESOLVED -> "신고하신 " + target + " 검토 결과: 숨김 처리했어요.";
			case REPORT_REJECTED -> "신고하신 " + target + " 검토 결과: 규정 위반이 아니었어요.";
			case STORE_REPORT_APPROVED -> "가게 제보가 반영됐어요.";
			case STORE_REPORT_REJECTED -> "가게 제보가 반려됐어요. 사유를 확인해 주세요.";
			case ACCOUNT_SUSPENDED -> "운영 정책에 따라 계정 이용이 정지됐어요.";
		};
	}

}

package com.calledshot.storereport;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.admin.AdminAction;
import com.calledshot.admin.AdminActionLogger;
import com.calledshot.admin.AdminTargetType;
import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageRepository;
import com.calledshot.image.ImageService;
import com.calledshot.notification.NotificationRequested;
import com.calledshot.notification.NotificationTargetType;
import com.calledshot.notification.NotificationType;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantRepository;
import com.calledshot.storereport.dto.AdminStoreReportResponse;
import com.calledshot.storereport.dto.StoreReportResponse;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/** 관리자의 가게 제보 심사. 승인하면 제보 종류에 따라 가게를 만들거나 숨기거나 고친다. */
@Service
@RequiredArgsConstructor
public class StoreReportReviewService {

	static final String CLOSED_REASON = "폐업";

	private final StoreReportRepository reportRepository;
	private final RestaurantRepository restaurantRepository;
	private final UserRepository userRepository;
	private final ImageRepository imageRepository;
	private final ImageService imageService;
	private final ApplicationEventPublisher events;
	private final AdminActionLogger actionLogger;
	private final Clock clock;

	public record Evidence(byte[] bytes, String contentType) {
	}

	/** 오래된 제보부터. type 이 null 이면 모든 종류. */
	@Transactional(readOnly = true)
	public PageResponse<AdminStoreReportResponse> queue(ApprovalStatus status, StoreReportType type,
			Pageable pageable) {
		Page<StoreReport> page = type == null ? reportRepository.findByStatusOrderByIdAsc(status, pageable)
				: reportRepository.findByStatusAndTypeOrderByIdAsc(status, type, pageable);
		Map<Long, String> nicknames = userRepository
				.findAllById(page.getContent().stream().map(StoreReport::getUserId).distinct().toList()).stream()
				.collect(Collectors.toMap(User::getId, User::getNickname));
		Map<Long, List<Long>> evidence = imageRepository
				.findByPurposeAndTargetIdInOrderBySortOrderAsc(ImagePurpose.STORE_EVIDENCE,
						page.getContent().stream().map(StoreReport::getId).toList())
				.stream()
				.collect(Collectors.groupingBy(Image::getTargetId,
						Collectors.mapping(Image::getId, Collectors.toList())));
		return PageResponse.of(page, report -> AdminStoreReportResponse.of(report, nicknames.get(report.getUserId()),
				evidence.getOrDefault(report.getId(), List.of())));
	}

	/** 그 제보에 붙은 증거 사진만 내준다. 처리 30일 뒤에는 지워져 없다. */
	@Transactional(readOnly = true)
	public Evidence evidence(Long reportId, Long imageId) {
		Image image = imageRepository.findById(imageId)
				.filter(found -> found.getPurpose() == ImagePurpose.STORE_EVIDENCE)
				.filter(found -> reportId.equals(found.getTargetId()))
				.orElseThrow(() -> new BusinessException(ErrorCode.EVIDENCE_NOT_FOUND));
		return new Evidence(imageService.read(image), image.getContentType());
	}

	/**
	 * 새 가게는 회원 가게로 만들고(업종 이름은 종류의 화면 이름) 폐업은 가게를 숨기며(사유 "폐업") 정보 수정은 적힌 칸만 고친다.
	 * 제보 행을 잠그고 처리하므로 같은 제보를 동시에 처리하거나 회원이 취소해도 한 번만 반영된다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public StoreReportResponse approve(Long adminId, Long reportId) {
		StoreReport report = pendingReport(reportId);
		Restaurant created = null;
		if (report.getType() == StoreReportType.NEW) {
			created = restaurantRepository.save(Restaurant.fromMember(report.getName(), report.getFoodGroup(),
					report.getFoodGroup().label(), null, report.getAddress(), report.point()));
		}
		else if (report.getType() == StoreReportType.UPDATE) {
			report.getRestaurant().applyMemberUpdate(report.getName(), report.getFoodGroup(), null,
					report.getAddress(), report.point());
		}
		report.approve(created, adminId, LocalDateTime.now(clock));
		actionLogger.log(adminId, AdminAction.APPROVE_STORE_REPORT, AdminTargetType.STORE_REPORT, reportId, null);
		events.publishEvent(NotificationRequested.to(report.getUserId(), NotificationType.STORE_REPORT_APPROVED,
				NotificationTargetType.STORE_REPORT, reportId, null));
		StoreReportResponse response = StoreReportResponse.of(report, evidenceCount(reportId));
		// 숨김은 바뀐 내용을 먼저 저장하고 영속성 컨텍스트를 비우므로 응답까지 만든 뒤 맨 끝에 한다.
		if (report.getType() == StoreReportType.CLOSURE) {
			restaurantRepository.setHidden(report.getRestaurant().getId(), true, CLOSED_REASON);
		}
		return response;
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public StoreReportResponse reject(Long adminId, Long reportId, String reason) {
		StoreReport report = pendingReport(reportId);
		String trimmed = reason.strip();
		report.reject(trimmed, adminId, LocalDateTime.now(clock));
		actionLogger.log(adminId, AdminAction.REJECT_STORE_REPORT, AdminTargetType.STORE_REPORT, reportId, trimmed);
		events.publishEvent(NotificationRequested.to(report.getUserId(), NotificationType.STORE_REPORT_REJECTED,
				NotificationTargetType.STORE_REPORT, reportId, null));
		return StoreReportResponse.of(report, evidenceCount(reportId));
	}

	private StoreReport pendingReport(Long reportId) {
		StoreReport report = reportRepository.findByIdForUpdate(reportId)
				.orElseThrow(() -> new BusinessException(ErrorCode.STORE_REPORT_NOT_FOUND));
		if (!report.isPending()) {
			throw new BusinessException(ErrorCode.STORE_REPORT_NOT_PENDING);
		}
		return report;
	}

	private int evidenceCount(Long reportId) {
		return imageRepository.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.STORE_EVIDENCE, reportId)
				.size();
	}

}

package com.calledshot.storereport;

import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageService;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.restaurant.RestaurantRepository;
import com.calledshot.storereport.dto.StoreReportResponse;
import com.calledshot.user.UserRepository;

/**
 * 가게 제보를 DB 에 저장한다. 회원당 처리 전 제보는 MAX_PENDING 개까지이고 같은 가게에 대한 처리 전 폐업·정보 수정 제보는
 * 하나까지. 같은 회원의 제보가 동시에 들어와도 한도를 넘지 않도록 회원 행을 잠그고 센다.
 */
@Component
@RequiredArgsConstructor
class StoreReportWriter {

	static final int MAX_PENDING = 5;
	/** 간판·안내문 글씨가 읽히도록 일반 사진과 같은 크기(긴 변 1600px)로 저장한다. */
	static final int EVIDENCE_MAX_EDGE = 1600;

	private final StoreReportRepository reportRepository;
	private final RestaurantRepository restaurantRepository;
	private final UserRepository userRepository;
	private final ImageService imageService;

	/** 잠그지 않고 미리 확인한다. 동시에 들어온 제보는 save 에서 잠근 뒤 다시 걸러진다. */
	@Transactional(readOnly = true)
	public void precheck(Long userId, StoreReportService.Draft draft) {
		if (draft.restaurantId() != null) {
			visibleRestaurant(draft.restaurantId());
		}
		checkLimits(userId, draft.restaurantId());
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public StoreReportResponse save(Long userId, StoreReportService.Draft draft, GeoPoint point,
			List<MultipartFile> files) {
		Restaurant restaurant = draft.restaurantId() == null ? null : visibleRestaurant(draft.restaurantId());
		userRepository.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		checkLimits(userId, draft.restaurantId());
		StoreReport report = reportRepository.save(switch (draft.type()) {
			case NEW -> StoreReport.newStore(userId, draft.name(), draft.foodGroup(), draft.address(), point,
					draft.description());
			case CLOSURE -> StoreReport.closure(userId, restaurant, draft.description());
			case UPDATE -> StoreReport.update(userId, restaurant, draft.name(), draft.foodGroup(), draft.address(),
					point, draft.description());
		});
		for (int i = 0; i < files.size(); i++) {
			Image image = imageService.store(files.get(i), ImagePurpose.STORE_EVIDENCE, userId, EVIDENCE_MAX_EDGE);
			image.attachTo(report.getId(), i);
		}
		return StoreReportResponse.of(report, files.size());
	}

	private void checkLimits(Long userId, Long restaurantId) {
		if (reportRepository.countByUserIdAndStatus(userId, ApprovalStatus.PENDING) >= MAX_PENDING) {
			throw new BusinessException(ErrorCode.TOO_MANY_PENDING_REPORTS);
		}
		if (restaurantId != null
				&& reportRepository.existsByUserIdAndRestaurantIdAndStatus(userId, restaurantId, ApprovalStatus.PENDING)) {
			throw new BusinessException(ErrorCode.DUPLICATE_PENDING_REPORT);
		}
	}

	private Restaurant visibleRestaurant(Long restaurantId) {
		return restaurantRepository.findById(restaurantId)
				.filter(found -> !found.isHidden())
				.orElseThrow(() -> new BusinessException(ErrorCode.RESTAURANT_NOT_FOUND));
	}

}

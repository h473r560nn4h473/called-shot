package com.calledshot.storereport;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.geo.GeoPoint;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageRepository;
import com.calledshot.image.ImageService;
import com.calledshot.image.ProcessedImage;
import com.calledshot.location.GeocodeService;
import com.calledshot.location.dto.GeocodeResponse;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.storereport.dto.StoreReportRequest;
import com.calledshot.storereport.dto.StoreReportResponse;

/** 회원의 가게 제보. 제보자는 관리자가 처리하기 전(PENDING)에만 취소할 수 있다. */
@Service
@RequiredArgsConstructor
public class StoreReportService {

	static final int MAX_EVIDENCE = 3;

	private final StoreReportRepository reportRepository;
	private final StoreReportWriter writer;
	private final ImageService imageService;
	private final ImageRepository imageRepository;
	private final GeocodeService geocodeService;

	/** 칸을 다듬은 제보 내용. 종류마다 필요한 칸은 이미 확인했다. */
	record Draft(StoreReportType type, Long restaurantId, String name, FoodGroup foodGroup, String address,
			String description) {
	}

	/**
	 * 주소 찾기(카카오 호출)와 증거 사진 처리는 DB 커넥션을 붙잡지 않도록 트랜잭션 밖에서 한다. 그 전에 한도·중복을 잠그지 않고
	 * 미리 확인해 어차피 거절될 제보로 카카오를 부르지 않는다. 저장할 때 회원 행을 잠그고 다시 확인한다.
	 */
	public StoreReportResponse submit(Long userId, StoreReportRequest request, List<MultipartFile> evidence) {
		List<MultipartFile> files = evidence == null ? List.of()
				: evidence.stream().filter(file -> !file.isEmpty()).toList();
		if (files.size() > MAX_EVIDENCE) {
			throw new BusinessException(ErrorCode.TOO_MANY_EVIDENCE);
		}
		if (!files.isEmpty() && request.type() != StoreReportType.CLOSURE) {
			throw new BusinessException(ErrorCode.EVIDENCE_ONLY_FOR_CLOSURE);
		}
		Draft draft = draftOf(request, files);
		writer.precheck(userId, draft);
		GeoPoint point = draft.address() == null ? null : geocode(draft.address());
		List<ProcessedImage> prepared = files.stream()
				.map(file -> imageService.prepare(file, StoreReportWriter.EVIDENCE_MAX_EDGE))
				.toList();
		return writer.save(userId, draft, point, prepared);
	}

	private Draft draftOf(StoreReportRequest request, List<MultipartFile> files) {
		String name = trimToNull(request.name());
		String address = trimToNull(request.address());
		String description = trimToNull(request.description());
		switch (request.type()) {
			case NEW -> {
				if (name == null || request.foodGroup() == null || address == null) {
					throw new BusinessException(ErrorCode.INVALID_INPUT, "새 가게는 이름·종류·주소를 모두 입력해 주세요.");
				}
				return new Draft(StoreReportType.NEW, null, name, request.foodGroup(), address, description);
			}
			case CLOSURE -> {
				requireRestaurant(request.restaurantId());
				if (files.isEmpty()) {
					throw new BusinessException(ErrorCode.EVIDENCE_REQUIRED);
				}
				return new Draft(StoreReportType.CLOSURE, request.restaurantId(), null, null, null, description);
			}
			default -> {
				requireRestaurant(request.restaurantId());
				if (name == null && request.foodGroup() == null && address == null) {
					throw new BusinessException(ErrorCode.INVALID_INPUT, "바꿀 이름·종류·주소 중 하나 이상을 입력해 주세요.");
				}
				return new Draft(StoreReportType.UPDATE, request.restaurantId(), name, request.foodGroup(), address,
						description);
			}
		}
	}

	private static void requireRestaurant(Long restaurantId) {
		if (restaurantId == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "제보할 가게를 골라 주세요.");
		}
	}

	private GeoPoint geocode(String address) {
		GeocodeResponse found = geocodeService.geocode(address);
		return new GeoPoint(found.lat(), found.lng());
	}

	@Transactional(readOnly = true)
	public PageResponse<StoreReportResponse> myReports(Long userId, Pageable pageable) {
		Page<StoreReport> page = reportRepository.findByUserIdOrderByIdDesc(userId, pageable);
		Map<Long, Long> evidenceCounts = imageRepository
				.findByPurposeAndTargetIdInOrderBySortOrderAsc(ImagePurpose.STORE_EVIDENCE,
						page.getContent().stream().map(StoreReport::getId).toList())
				.stream()
				.collect(Collectors.groupingBy(Image::getTargetId, Collectors.counting()));
		return PageResponse.of(page,
				report -> StoreReportResponse.of(report, evidenceCounts.getOrDefault(report.getId(), 0L).intValue()));
	}

	/** 처리 전 제보를 취소한다. 공개된 적 없는 제보라 기록을 남기지 않고 사진과 함께 지운다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void cancel(Long userId, Long reportId) {
		StoreReport report = reportRepository.findByIdForUpdate(reportId)
				.orElseThrow(() -> new BusinessException(ErrorCode.STORE_REPORT_NOT_FOUND));
		if (!report.isSubmittedBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		if (!report.isPending()) {
			throw new BusinessException(ErrorCode.STORE_REPORT_NOT_PENDING);
		}
		imageRepository.findByPurposeAndTargetIdOrderBySortOrderAsc(ImagePurpose.STORE_EVIDENCE, reportId)
				.forEach(imageService::delete);
		reportRepository.delete(report);
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}

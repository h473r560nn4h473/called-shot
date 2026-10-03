package com.calledshot.storereport;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.entity.ApprovalStatus;
import com.calledshot.image.Image;
import com.calledshot.image.ImageService;

/**
 * 증거 사진은 심사에만 쓰므로 관리자가 처리(승인·반려)하고 30일이 지나면 지운다. 처리 전 제보의 사진은 건드리지 않는다.
 * 처리한 제보는 다시 바뀌지 않아(회원은 처리 전에만 취소할 수 있다) 행을 잠그고 다시 확인하지 않아도 된다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoreReportEvidenceCleaner {

	static final int KEEP_DAYS = 30;
	private static final int BATCH_SIZE = 100;
	private static final Set<ApprovalStatus> PROCESSED = EnumSet.of(ApprovalStatus.APPROVED, ApprovalStatus.REJECTED);

	private final StoreReportRepository reportRepository;
	private final ImageService imageService;

	/** now 기준 30일 넘게 지난 증거 사진을 지우고 지운 개수를 돌려준다. 한 번에 최대 100장씩 처리한다. */
	@Transactional
	public int deleteExpired(LocalDateTime now) {
		List<Image> expired = reportRepository.findEvidenceReviewedBefore(PROCESSED, now.minusDays(KEEP_DAYS),
				PageRequest.of(0, BATCH_SIZE));
		expired.forEach(imageService::delete);
		if (!expired.isEmpty()) {
			log.info("오래된 가게 제보 증거 사진 {}장 삭제", expired.size());
		}
		return expired.size();
	}

}

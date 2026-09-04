package com.calledshot.publicdata;

import java.util.Arrays;
import java.util.List;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 실행 옵션으로 가게 가져오기를 돌리고 끝낸다. 웹 요청으로는 돌리지 않는다.
 * 예: {@code --calledshot.import-stores=all} 또는 {@code --calledshot.import-stores=11 --calledshot.import-resume}(시도코드는 쉼표로 이어 여러 개를 줄 수 있다).
 * 종료 코드는 다 받으면 0이고 받지 못한 시·도가 있으면 1이며 키·옵션이 잘못됐거나 API 가 키를 거절하면 2다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImportRunner implements ApplicationRunner {

	static final String STORES_OPTION = "calledshot.import-stores";
	static final String RESUME_OPTION = "calledshot.import-resume";

	/** 앱을 끝내는 방법. 테스트에서는 실제로 끝내지 않는다. */
	public interface ExitHandler {

		void exit(int code);

	}

	private final StoreImporter storeImporter;
	private final PublicDataProperties properties;
	private final ExitHandler exitHandler;

	@Override
	public void run(ApplicationArguments args) {
		if (!args.containsOption(STORES_OPTION)) {
			return;
		}
		if (!properties.enabled()) {
			log.error("PUBLIC_DATA_SERVICE_KEY 가 비어 있어 가게를 가져올 수 없습니다. backend/.env 에 디코딩 키를 넣어 주세요.");
			exitHandler.exit(2);
			return;
		}
		List<String> provinces = provinces(args.getOptionValues(STORES_OPTION));
		List<String> unknown = provinces.stream().filter(code -> !Provinces.ALL.contains(code)).toList();
		if (provinces.isEmpty() || !unknown.isEmpty()) {
			log.error("알 수 없는 시도코드 {}. 쓸 수 있는 값: all 또는 {}", unknown, Provinces.ALL);
			exitHandler.exit(2);
			return;
		}
		ImportSummary summary;
		try {
			summary = storeImporter.run(provinces, args.containsOption(RESUME_OPTION));
		}
		catch (PublicDataApiException e) {
			log.error("상가정보 API 가 요청을 거절했습니다. 인증키와 하루 사용 한도를 확인해 주세요. ({})", e.getMessage());
			exitHandler.exit(2);
			return;
		}
		log.info("가게 가져오기 결과: 넣음 {} 바꿈 {} 버림 {} 기타로 분류 {} 실패한 시·도 {}", summary.inserted(),
				summary.updated(), summary.skipped(), summary.fallback(), summary.failedProvinces());
		exitHandler.exit(summary.failedProvinces().isEmpty() ? 0 : 1);
	}

	private static List<String> provinces(List<String> values) {
		List<String> codes = values.stream()
				.flatMap(value -> Arrays.stream(value.split(",")))
				.map(String::strip)
				.filter(code -> !code.isEmpty())
				.distinct()
				.toList();
		return codes.equals(List.of("all")) ? Provinces.ALL : codes;
	}

}

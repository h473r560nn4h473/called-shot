package com.calledshot.report;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** app.report.auto-hide-threshold: 서로 다른 회원의 처리 전 신고가 이만큼 모이면 대상을 숨긴다. */
@ConfigurationProperties(prefix = "app.report")
public record ReportProperties(int autoHideThreshold) {

	public ReportProperties {
		if (autoHideThreshold < 1) {
			throw new IllegalArgumentException("app.report.auto-hide-threshold 는 1 이상이어야 합니다.");
		}
	}

}

package com.calledshot.global.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 app.* 설정. adminEmails 는 관리자 명단(쉼표로 구분한 이메일). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(List<String> adminEmails) {
}

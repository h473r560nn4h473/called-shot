package com.calledshot.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 app.* 설정. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String adminEmail) {
}

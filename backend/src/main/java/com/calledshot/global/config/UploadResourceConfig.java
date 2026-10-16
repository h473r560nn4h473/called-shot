package com.calledshot.global.config;

import java.time.Duration;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.calledshot.image.UploadProperties;

/**
 * /uploads/** 요청에 업로드 폴더의 파일을 그대로 내준다. 운영에서는 nginx 가 같은 폴더를 같은 캐시 기간으로 직접 내주므로
 * 주로 로컬 개발과 테스트에서 쓰인다.
 * 파일 이름이 매번 새로 지은 임의 이름이라 한 주소의 내용은 바뀌지 않으므로 브라우저가 한동안 다시 받지 않게 한다.
 * 지운 사진은 이미 본 브라우저에 그 기간만큼 남을 수 있어 기간을 짧게 둔다.
 * 웹 계층만 띄우는 테스트(@WebMvcTest)에도 이 설정이 포함되므로 필요한 설정값을 여기서 직접 등록한다.
 */
@Configuration
@EnableConfigurationProperties(UploadProperties.class)
@RequiredArgsConstructor
public class UploadResourceConfig implements WebMvcConfigurer {

	private final UploadProperties uploadProperties;

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		String location = uploadProperties.root().toUri().toString();
		registry.addResourceHandler("/uploads/**")
				.addResourceLocations(location.endsWith("/") ? location : location + "/")
				.setCacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic());
	}

}

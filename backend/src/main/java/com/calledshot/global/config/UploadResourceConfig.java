package com.calledshot.global.config;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.calledshot.image.UploadProperties;

/**
 * /uploads/** 요청에 업로드 폴더의 파일을 그대로 내준다.
 * 운영에서는 Nginx가 같은 폴더를 직접 서빙하므로 주로 로컬 개발과 테스트에서 쓰인다.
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
				.addResourceLocations(location.endsWith("/") ? location : location + "/");
	}

}

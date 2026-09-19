package com.calledshot.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** @Scheduled 작업(영수증 정리 등)을 켠다. 서버가 한 대라 중복 실행 방지(분산 잠금)는 두지 않는다. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}

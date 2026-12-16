package com.busan.orora.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 메일 비동기 발송(@Async)과 오래된 인증 기록 정리(@Scheduled)를 켭니다.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}

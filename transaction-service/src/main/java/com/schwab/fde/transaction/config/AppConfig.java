package com.schwab.fde.transaction.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring's @Scheduled support for the RetryProcessor.
 */
@Configuration
@EnableScheduling
public class AppConfig {
}

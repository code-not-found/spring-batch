package com.codenotfound.batch;

import org.springframework.batch.core.configuration.JobRegistry;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TaskConfig {

  // Spring Cloud Task needs a JobRegistry for spring.cloud.task.batch.fail-on-job-failure, and
  // Spring Boot 4 no longer creates one: a MapJobRegistry registers all Job beans by itself
  @Bean
  public JobRegistry jobRegistry() {
    return new MapJobRegistry();
  }
}

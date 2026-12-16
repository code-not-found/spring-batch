package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.task.listener.annotation.AfterTask;
import org.springframework.cloud.task.listener.annotation.BeforeTask;
import org.springframework.cloud.task.repository.TaskExecution;
import org.springframework.stereotype.Component;

@Component
public class TaskExecutionLogger {

  private static final Logger LOGGER = LoggerFactory.getLogger(TaskExecutionLogger.class);

  @BeforeTask
  public void beforeTask(TaskExecution taskExecution) {
    LOGGER.info("task '{}' started, execution id {}", taskExecution.getTaskName(),
        taskExecution.getExecutionId());
  }

  @AfterTask
  public void afterTask(TaskExecution taskExecution) {
    LOGGER.info("task '{}' ended with exit code {}", taskExecution.getTaskName(),
        taskExecution.getExitCode());
  }
}

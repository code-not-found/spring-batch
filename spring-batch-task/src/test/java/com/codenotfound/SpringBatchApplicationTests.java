package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.cloud.task.listener.TaskException;
import org.springframework.cloud.task.repository.TaskExecution;
import org.springframework.cloud.task.repository.TaskExplorer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private TaskExplorer taskExplorer;

  @Autowired
  private JobRepository jobRepository;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputDir.resolve("persons.txt").toUri().toString());
  }

  @Test
  void recordsTheRunAsATask() {
    // the application ran the job when it started, inside the task
    TaskExecution taskExecution =
        taskExplorer.getLatestTaskExecutionForTaskName("capitalize-names-task");
    assertThat(taskExecution.getExitCode()).isZero();
    assertThat(taskExecution.getEndTime()).isAfterOrEqualTo(taskExecution.getStartTime());

    Set<Long> jobExecutionIds =
        taskExplorer.getJobExecutionIdsByTaskExecutionId(taskExecution.getExecutionId());
    assertThat(jobExecutionIds).singleElement()
        .extracting(id -> jobRepository.getJobExecution(id).getStatus())
        .isEqualTo(BatchStatus.COMPLETED);
  }

  @Test
  void endsTheTaskWithAnErrorWhenTheJobFails(CapturedOutput output) {
    assertThatThrownBy(() -> SpringApplication.run(SpringBatchApplication.class,
        "--app.input-file=classpath:csv/missing.csv",
        "--app.output-file=" + outputDir.resolve("failed.txt").toUri()))
        .isInstanceOf(TaskException.class);

    assertThat(output).contains("task 'capitalize-names-task' ended with exit code 1");
  }
}

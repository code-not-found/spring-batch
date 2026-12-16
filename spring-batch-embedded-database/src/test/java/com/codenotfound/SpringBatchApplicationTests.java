package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = "spring.batch.job.enabled=false")
@SpringBatchTest
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private JobOperatorTestUtils jobOperatorTestUtils;

  @Autowired
  private JdbcClient jdbcClient;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputDir.resolve("persons.txt").toUri().toString());
  }

  @Test
  void storesTheMetadataOfEveryRun() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();
    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

    Map<String, Object> stepExecution = jdbcClient.sql("""
        SELECT STEP_NAME, STATUS, READ_COUNT, WRITE_COUNT, COMMIT_COUNT
        FROM BATCH_STEP_EXECUTION
        WHERE JOB_EXECUTION_ID = ?""")
        .param(jobExecution.getId())
        .query().singleRow();

    assertThat(stepExecution).containsEntry("STEP_NAME", "capitalizeNamesStep")
        .containsEntry("STATUS", "COMPLETED")
        .containsEntry("READ_COUNT", 2L)
        .containsEntry("WRITE_COUNT", 2L)
        .containsEntry("COMMIT_COUNT", 1L);
  }

  @Test
  void runsAJobInstanceOnlyOnce() throws Exception {
    JobParameters jobParameters = jobOperatorTestUtils.getUniqueJobParameters();
    assertThat(jobOperatorTestUtils.startJob(jobParameters).getStatus())
        .isEqualTo(BatchStatus.COMPLETED);

    assertThatThrownBy(() -> jobOperatorTestUtils.startJob(jobParameters))
        .isInstanceOf(JobInstanceAlreadyCompleteException.class);
  }
}

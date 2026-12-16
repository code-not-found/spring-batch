package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = "spring.batch.job.enabled=false")
@SpringBatchTest
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private JobOperatorTestUtils jobOperatorTestUtils;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputDir.resolve("persons.txt").toUri().toString());
  }

  @Test
  void convertNamesJob() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();

    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(Files.readAllLines(outputDir.resolve("persons.txt")))
        .hasSize(10).startsWith("JACK, DOE", "JAKE, DOE").endsWith("JULIA, DOE");
  }
}

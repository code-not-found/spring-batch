package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = "spring.batch.job.enabled=false")
@SpringBatchTest
class SpringBatchApplicationTests {

  @TempDir
  static Path workDir;

  @Autowired
  private JobOperatorTestUtils jobOperatorTestUtils;

  @DynamicPropertySource
  static void files(DynamicPropertyRegistry registry) {
    registry.add("app.input-dir", () -> workDir.resolve("inputs").toString());
    registry.add("app.output-file", () -> workDir.resolve("persons.txt").toUri().toString());
  }

  @BeforeEach
  void copyInputFiles() throws IOException {
    Path inputDir = Files.createDirectories(workDir.resolve("inputs"));
    for (String file : new String[] {"persons1.csv", "persons2.csv"}) {
      Files.copy(new ClassPathResource("csv/" + file).getInputStream(), inputDir.resolve(file));
    }
    Files.writeString(inputDir.resolve("readme.txt"), "not a CSV file");
  }

  @Test
  void capitalizeNamesJob() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();

    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(Files.readAllLines(workDir.resolve("persons.txt"))).hasSize(8)
        .startsWith("JESSICA, DOE").endsWith("JOE, DOE");
    // the CSV files are deleted, other files are left alone
    assertThat(workDir.resolve("inputs")).isDirectoryNotContaining("glob:**.csv")
        .isDirectoryContaining("glob:**/readme.txt");
  }
}

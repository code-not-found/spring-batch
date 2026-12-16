package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.codenotfound.batch.CapitalizeNamesJobScheduler;

// runs the scheduler every second, to keep the test short
@SpringBootTest(properties = "app.schedule.cron=* * * * * *")
@AutoConfigureMockMvc
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private MockMvcTester mockMvc;

  @Autowired
  private CapitalizeNamesJobScheduler scheduler;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputFile().toUri().toString());
  }

  private static Path outputFile() {
    return outputDir.resolve("persons.txt");
  }

  @BeforeEach
  @AfterEach
  void disableScheduleAndDeleteOutput() throws IOException {
    scheduler.setEnabled(false);
    Files.deleteIfExists(outputFile());
  }

  @Test
  void runsTheJobOnceTheScheduleIsEnabled() {
    assertThat(mockMvc.get().uri("/schedule")).hasStatusOk()
        .bodyJson().extractingPath("$.enabled").isEqualTo(false);

    assertThat(mockMvc.post().uri("/schedule/enable")).hasStatusOk()
        .bodyJson().extractingPath("$.enabled").isEqualTo(true);

    await().atMost(Duration.ofSeconds(5))
        .untilAsserted(() -> assertThat(outputFile()).hasContent("JOHN, DOE\nJANE, DOE"));

    assertThat(mockMvc.post().uri("/schedule/disable")).hasStatusOk()
        .bodyJson().extractingPath("$.enabled").isEqualTo(false);
  }

  @Test
  void doesNotRunTheJobWhileTheScheduleIsDisabled() throws Exception {
    scheduler.runJob();

    assertThat(outputFile()).doesNotExist();
  }
}

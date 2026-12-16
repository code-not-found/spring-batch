package com.codenotfound.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

class FileDeletingTaskletTests {

  @TempDir
  Path inputDir;

  @Test
  void failsWhenTheFolderDoesNotExist() {
    FileDeletingTasklet tasklet = new FileDeletingTasklet(inputDir.resolve("missing"), "*.csv");

    assertThatThrownBy(() -> tasklet.execute(null, null))
        .isInstanceOf(UncheckedIOException.class)
        .hasCauseInstanceOf(NoSuchFileException.class);
  }

  @Test
  void finishesWhenThereIsNothingToDelete() {
    FileDeletingTasklet tasklet = new FileDeletingTasklet(inputDir, "*.csv");

    assertThat(tasklet.execute(null, null)).isEqualTo(RepeatStatus.FINISHED);
  }
}

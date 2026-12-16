package com.codenotfound.batch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

public class FileDeletingTasklet implements Tasklet {

  private static final Logger LOGGER = LoggerFactory.getLogger(FileDeletingTasklet.class);

  private final Path directory;
  private final String glob;

  public FileDeletingTasklet(Path directory, String glob) {
    this.directory = directory;
    this.glob = glob;
  }

  @Override
  public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
    try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, glob)) {
      for (Path file : files) {
        Files.delete(file);
        LOGGER.info("deleted '{}'", file.getFileName());
      }
    } catch (IOException e) {
      throw new UncheckedIOException("unable to delete the files in " + directory, e);
    }

    return RepeatStatus.FINISHED;
  }
}

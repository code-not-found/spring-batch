package com.codenotfound.batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.core.io.FileSystemResource;

import com.codenotfound.model.Person;

class PersonItemWriterTests {

  @TempDir
  Path outputDir;

  @Test
  void writesTheHeaderAndOneLinePerPerson() throws Exception {
    Path outputFile = outputDir.resolve("persons.csv");
    FlatFileItemWriter<Person> writer =
        new ConvertNamesJobConfig().writer(new FileSystemResource(outputFile));

    writer.open(new ExecutionContext());
    try {
      writer.write(Chunk.of(new Person("JACK", "DOE"), new Person("JANE", "DOE")));
    } finally {
      writer.close();
    }

    assertThat(Files.readAllLines(outputFile))
        .containsExactly("FIRST_NAME;LAST_NAME", "JACK;DOE", "JANE;DOE");
  }
}

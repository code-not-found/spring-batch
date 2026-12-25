# Spring Batch ItemWriter Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-itemwriter/)._

This guide walks you through the process of building a [Spring Batch](https://spring.io/projects/spring-batch) `FlatFileItemWriter` from its parts, to write a CSV file with a header line and another delimiter, with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application with a batch job that reads persons from a CSV file, converts the names to upper case and writes the persons to a new CSV file, with a header line and a semicolon between the fields. One test runs the writer on its own, without Spring, and another one runs the whole job.

## What You Need

* About 6 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the job keeps its state in memory, so you don't need a database.

This tutorial builds on the [Spring Batch ItemReader Example](../spring-batch-itemreader/README.md). The `pom.xml`, the application class, the input file, the `PersonFieldSetMapper` and the processor are the same, only the writer is new.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## How a FlatFileItemWriter Works

A [`FlatFileItemWriter`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-writer.html) is the mirror image of the `FlatFileItemReader`. It hands every item to a `LineAggregator`, which turns it into a line, and writes the line to the file. For delimited and fixed-width files, the line aggregator works in two steps:

1. A [`FieldExtractor`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-writer.html#FieldExtractor) extracts the values to write from the item, as an array.
2. The line aggregator joins the values into a line: the `DelimitedLineAggregator` with a delimiter between them, the `FormatterLineAggregator` with a format string such as `%-10s%-10s` for fixed-width columns.

```mermaid
flowchart TD
    A[PersonNameProcessor] -->|Person| B[FlatFileItemWriter]
    B -->|Person| C[DelimitedLineAggregator]
    C -->|Person| D[RecordFieldExtractor]
    D -->|values| C
    C -->|line| B
    B -->|line| E[persons.csv]
```

The `FlatFileItemWriterBuilder` of the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md) creates the same objects: `delimited()` creates a `DelimitedLineAggregator`, and `names()` a field extractor for those fields.

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-itemwriter
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── SpringBatchApplication.java
    │   │   ├── batch
    │   │   │   ├── ConvertNamesJobConfig.java
    │   │   │   ├── PersonFieldSetMapper.java
    │   │   │   └── PersonNameProcessor.java
    │   │   └── model
    │   │       └── Person.java
    │   └── resources
    │       ├── application.yml
    │       └── csv
    │           └── persons.csv
    └── test/java/com/codenotfound
        ├── SpringBatchApplicationTests.java
        └── batch
            └── PersonItemWriterTests.java
```

## Building the Writer

The `writer` bean in `ConvertNamesJobConfig` puts the parts together:

* The [`RecordFieldExtractor`](https://docs.spring.io/spring-batch/reference/api/org/springframework/batch/infrastructure/item/file/transform/RecordFieldExtractor.html) extracts the components of a record, in the order in which the record declares them. `setNames()` selects or reorders them. For a class with getters, the `BeanWrapperFieldExtractor` does the same.
* The `DelimitedLineAggregator` joins the values with a semicolon. The default delimiter is a comma.
* The `FlatFileItemWriter` gets the output file and the line aggregator in its constructor. As for the reader, the name is the key under which the writer saves its state (the position in the file) in the job repository.
* The header callback writes the first line of the file, before the first item. A footer callback (`setFooterCallback()`) writes the last line, after the last item.

```java
  @Bean
  public FlatFileItemWriter<Person> writer(@Value("${app.output-file}") WritableResource outputFile) {
    // extracts the values to write from a Person: all record components, in declaration order
    RecordFieldExtractor<Person> fieldExtractor = new RecordFieldExtractor<>(Person.class);

    // joins the extracted values into one line
    DelimitedLineAggregator<Person> lineAggregator = new DelimitedLineAggregator<>();
    lineAggregator.setDelimiter(";");
    lineAggregator.setFieldExtractor(fieldExtractor);

    FlatFileItemWriter<Person> writer = new FlatFileItemWriter<>(outputFile, lineAggregator);
    writer.setName("personItemWriter");
    // the first line of the file names the columns
    writer.setHeaderCallback(headerWriter -> headerWriter.write("FIRST_NAME;LAST_NAME"));

    return writer;
  }
```

The reader is the one of the [Spring Batch ItemReader Example](../spring-batch-itemreader/README.md), this time created with the builder: `linesToSkip(1)` skips the header of the input file, and `fieldSetMapper()` sets our `PersonFieldSetMapper`, which removes the spaces around the names.

```java
package com.codenotfound.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.transform.DelimitedLineAggregator;
import org.springframework.batch.infrastructure.item.file.transform.RecordFieldExtractor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;

import com.codenotfound.model.Person;

@Configuration
public class ConvertNamesJobConfig {

  @Bean
  public Job convertNamesJob(JobRepository jobRepository, Step convertNamesStep) {
    return new JobBuilder("convertNamesJob", jobRepository)
        .start(convertNamesStep)
        .build();
  }

  @Bean
  public Step convertNamesStep(JobRepository jobRepository, FlatFileItemReader<Person> reader,
      PersonNameProcessor processor, FlatFileItemWriter<Person> writer) {
    return new StepBuilder("convertNamesStep", jobRepository)
        .<Person, Person>chunk(10)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .build();
  }

  @Bean
  public FlatFileItemReader<Person> reader(@Value("${app.input-file}") Resource inputFile) {
    return new FlatFileItemReaderBuilder<Person>()
        .name("personItemReader")
        .resource(inputFile)
        .linesToSkip(1)
        .delimited()
        .names("firstName", "lastName")
        .fieldSetMapper(new PersonFieldSetMapper())
        .build();
  }
```

The output file is now a CSV file too:

```yaml
app:
  # the CSV file with the persons to convert, the first line is a header
  input-file: classpath:csv/persons.csv
  # the CSV file the converted persons are written to, created or overwritten by the job
  output-file: file:target/persons.csv
```

## Testing the Writer

Like a reader, an `ItemWriter` is a plain Java object that you can test without Spring. `PersonItemWriterTests` creates the writer with the `writer()` method of our configuration class, and does what the step does:

1. `open()` creates the file and writes the header.
2. `write()` writes a [`Chunk`](https://docs.spring.io/spring-batch/reference/api/org/springframework/batch/infrastructure/item/Chunk.html) of items: the step calls it once per chunk, with all the items of that chunk.
3. `close()` closes the file.

```java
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
```

`SpringBatchApplicationTests` runs the whole job and checks the output file: the header and ten persons.

```java
  @Test
  void convertNamesJob() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();

    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(Files.readAllLines(outputDir.resolve("persons.csv")))
        .hasSize(11).startsWith("FIRST_NAME;LAST_NAME", "JACK;DOE").endsWith("JULIA;DOE");
  }
```

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

The output of the job test:

```text
2026-12-16T18:12:50.119+01:00  INFO 19636 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=convertNamesJob]] launched with the following parameters: [{JobParameter{name='batch.random', value=4082797382455119503, type=class java.lang.Long, identifying=true}}]
2026-12-16T18:12:50.122+01:00  INFO 19636 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [convertNamesStep]
2026-12-16T18:12:50.139+01:00  INFO 19636 --- [           main] c.c.batch.PersonNameProcessor            : converting 'Person[firstName=Jack, lastName=Doe]' into 'Person[firstName=JACK, lastName=DOE]'
2026-12-16T18:12:50.141+01:00  INFO 19636 --- [           main] c.c.batch.PersonNameProcessor            : converting 'Person[firstName=Jake, lastName=Doe]' into 'Person[firstName=JAKE, lastName=DOE]'
...
2026-12-16T18:12:50.145+01:00  INFO 19636 --- [           main] c.c.batch.PersonNameProcessor            : converting 'Person[firstName=Julia, lastName=Doe]' into 'Person[firstName=JULIA, lastName=DOE]'
2026-12-16T18:12:50.149+01:00  INFO 19636 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [convertNamesStep] executed in 27ms
2026-12-16T18:12:50.151+01:00  INFO 19636 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=convertNamesJob]] completed with the following parameters: [{JobParameter{name='batch.random', value=4082797382455119503, type=class java.lang.Long, identifying=true}}] and the following status: [COMPLETED] in 29ms
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.660 s -- in com.codenotfound.SpringBatchApplicationTests
```

## Running the Job

Package the application and run it:

```bash
./mvnw package
java -jar target/spring-batch-itemwriter-0.0.1-SNAPSHOT.jar
```

The persons are in `target/persons.csv`, after the header line:

```text
FIRST_NAME;LAST_NAME
JACK;DOE
JAKE;DOE
JANE;DOE
JASMIN;DOE
JENNIFER;DOE
JESSICA;DOE
JOE;DOE
JOHN;DOE
JOSH;DOE
JULIA;DOE
```

## Summary

You built a `FlatFileItemWriter` from a `RecordFieldExtractor` and a `DelimitedLineAggregator`, wrote a header line with a callback, and tested the writer on its own.

Next: read several input files in one step, and clean them up afterwards in a second step, in the [Spring Batch Tasklet Example](../spring-batch-tasklet/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

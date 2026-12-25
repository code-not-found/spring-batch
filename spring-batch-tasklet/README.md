# Spring Batch Tasklet Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-tasklet/)._

This guide walks you through the process of adding a [Spring Batch](https://spring.io/projects/spring-batch) `Tasklet` step to a job, to clean up the input files once they are processed, with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application with a batch job of two steps. The first step reads all CSV files in a folder, converts the names of the persons in them to upper case and writes the persons to a text file. The second step, a tasklet, deletes the CSV files. A test runs the job and checks the output file and the input folder.

## What You Need

* About 9 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the job keeps its state in memory, so you don't need a database.

This tutorial builds on the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md). The `pom.xml`, the application class, the `Person` record and the processor are the same.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## What is a Spring Batch Tasklet?

Spring Batch offers two ways to implement a step:

* A [chunk-oriented step](https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing.html) reads, processes and writes items, a chunk at a time. That is what the steps in the previous tutorials did.
* A [tasklet step](https://docs.spring.io/spring-batch/reference/step/tasklet.html) runs a `Tasklet`: an interface with one method, `execute()`, that does a single task. The step calls `execute()` until it returns `RepeatStatus.FINISHED` or throws an exception.

| Question | Answer |
| --- | --- |
| When do I use a tasklet? | When a step does one task instead of processing items: calling a stored procedure, running a script, cleaning up files. |
| How does a tasklet work? | The step calls `execute()` in a transaction, again and again for as long as it returns `RepeatStatus.CONTINUABLE`. |
| Is a tasklet often used? | Less than chunks: to process large volumes of items, you use a chunk-oriented step. |
| What is a typical use case? | Preparing or cleaning up resources before or after the main processing. |

Our job converts the persons in a folder of CSV files, and then deletes the files, so that the next run doesn't convert them again:

```mermaid
flowchart TD
    A[capitalizeNamesJob] --> B[capitalizeNamesStep]
    B -->|reads| C[inputs/*.csv]
    B -->|writes| D[persons.txt]
    B -->|completed| E[deleteFilesStep]
    E -->|deletes| C
```

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-tasklet
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── SpringBatchApplication.java
    │   │   ├── batch
    │   │   │   ├── CapitalizeNamesJobConfig.java
    │   │   │   ├── FileDeletingTasklet.java
    │   │   │   └── PersonItemProcessor.java
    │   │   └── model
    │   │       └── Person.java
    │   └── resources
    │       └── application.yml
    └── test
        ├── java/com/codenotfound
        │   ├── SpringBatchApplicationTests.java
        │   └── batch
        │       └── FileDeletingTaskletTests.java
        └── resources/csv
            ├── persons1.csv
            └── persons2.csv
```

## Creating the Tasklet

`FileDeletingTasklet` implements the `Tasklet` interface. It deletes the files in a folder whose name matches a glob pattern such as `*.csv`, logs every file it deleted, and returns `RepeatStatus.FINISHED`: the work is done in one call.

`execute()` gets a `StepContribution`, to update the counters of the step (for example `incrementWriteCount()`), and a `ChunkContext`, to reach the step and job execution. We need neither.

If a file can't be deleted, the tasklet throws an exception, which makes the step and the job fail.

```java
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
```

## Configuring the Job

`CapitalizeNamesJobConfig` changes in three places compared to the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md).

The job has a second step: `next(deleteFilesStep)` runs it after `capitalizeNamesStep` completed. When the first step fails, the job stops and fails, and the input files are kept, so you can run the job again.

`deleteFilesStep` is a tasklet step: `tasklet()` instead of `chunk()`. The `fileDeletingTasklet` bean deletes the `*.csv` files in the input folder.

```java
  @Bean
  public Job capitalizeNamesJob(JobRepository jobRepository, Step capitalizeNamesStep,
      Step deleteFilesStep) {
    return new JobBuilder("capitalizeNamesJob", jobRepository)
        .start(capitalizeNamesStep)
        .next(deleteFilesStep)
        .build();
  }
```

```java
  @Bean
  public Step deleteFilesStep(JobRepository jobRepository, FileDeletingTasklet fileDeletingTasklet) {
    return new StepBuilder("deleteFilesStep", jobRepository)
        .tasklet(fileDeletingTasklet)
        .build();
  }
```

```java
  @Bean
  public FileDeletingTasklet fileDeletingTasklet(@Value("${app.input-dir}") Path inputDir) {
    return new FileDeletingTasklet(inputDir, INPUT_FILES);
  }
```

The reader reads several files: a [`MultiResourceItemReader`](https://docs.spring.io/spring-batch/reference/readers-and-writers/multi-file-input.html) reads them one after the other, in the order of their names, with a delegate reader that does the actual reading. The delegate is our `FlatFileItemReader` without a file: the `MultiResourceItemReader` gives it one file after the other.

* `resources()` takes the location pattern of the files, here `file:` followed by the input folder and `*.csv`. Spring Batch 6.1 added location patterns to the builder, so you no longer need to resolve them into resources yourself.
* `strict(true)` makes the step fail when there are no files to read. Without it, the reader logs a warning and the job completes without doing anything.
* [`@StepScope`](https://docs.spring.io/spring-batch/reference/step/late-binding.html) creates the reader when the step starts, instead of when the application starts. The builder looks for the files when it is called, so without `@StepScope` the reader would only know the files that existed when the application started. In the test, which copies the files after the application started, the step then fails with "No resources to read".

```java
  @Bean
  @StepScope
  public MultiResourceItemReader<Person> reader(@Value("${app.input-dir}") Path inputDir) {
    return new MultiResourceItemReaderBuilder<Person>()
        .name("multiPersonItemReader")
        .resources(inputDir.toUri() + INPUT_FILES)
        .delegate(personReader())
        .strict(true)
        .build();
  }

  private FlatFileItemReader<Person> personReader() {
    return new FlatFileItemReaderBuilder<Person>()
        .name("personItemReader")
        .delimited()
        .names("firstName", "lastName")
        .targetType(Person.class)
        .build();
  }
```

The complete class:

```java
package com.codenotfound.batch;

import java.nio.file.Path;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.MultiResourceItemReader;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.infrastructure.item.file.builder.MultiResourceItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.WritableResource;

import com.codenotfound.model.Person;

@Configuration
public class CapitalizeNamesJobConfig {

  private static final String INPUT_FILES = "*.csv";

  @Bean
  public Job capitalizeNamesJob(JobRepository jobRepository, Step capitalizeNamesStep,
      Step deleteFilesStep) {
    return new JobBuilder("capitalizeNamesJob", jobRepository)
        .start(capitalizeNamesStep)
        .next(deleteFilesStep)
        .build();
  }

  @Bean
  public Step capitalizeNamesStep(JobRepository jobRepository,
      MultiResourceItemReader<Person> reader, PersonItemProcessor processor,
      FlatFileItemWriter<Person> writer) {
    return new StepBuilder("capitalizeNamesStep", jobRepository)
        .<Person, Person>chunk(10)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .build();
  }

  @Bean
  public Step deleteFilesStep(JobRepository jobRepository, FileDeletingTasklet fileDeletingTasklet) {
    return new StepBuilder("deleteFilesStep", jobRepository)
        .tasklet(fileDeletingTasklet)
        .build();
  }

  @Bean
  @StepScope
  public MultiResourceItemReader<Person> reader(@Value("${app.input-dir}") Path inputDir) {
    return new MultiResourceItemReaderBuilder<Person>()
        .name("multiPersonItemReader")
        .resources(inputDir.toUri() + INPUT_FILES)
        .delegate(personReader())
        .strict(true)
        .build();
  }

  private FlatFileItemReader<Person> personReader() {
    return new FlatFileItemReaderBuilder<Person>()
        .name("personItemReader")
        .delimited()
        .names("firstName", "lastName")
        .targetType(Person.class)
        .build();
  }

  @Bean
  public PersonItemProcessor processor() {
    return new PersonItemProcessor();
  }

  @Bean
  public FlatFileItemWriter<Person> writer(@Value("${app.output-file}") WritableResource outputFile) {
    return new FlatFileItemWriterBuilder<Person>()
        .name("personItemWriter")
        .resource(outputFile)
        .delimited()
        .delimiter(", ")
        .names("firstName", "lastName")
        .build();
  }

  @Bean
  public FileDeletingTasklet fileDeletingTasklet(@Value("${app.input-dir}") Path inputDir) {
    return new FileDeletingTasklet(inputDir, INPUT_FILES);
  }
}
```

The `application.yml` file sets the input folder instead of an input file. Spring converts the value to a `Path`, relative to the folder the application runs in.

```yaml
app:
  # the folder with the CSV files to convert: the job reads all *.csv files in it, and deletes them
  # when they are all converted
  input-dir: target/inputs
  # the file the converted persons are written to, created or overwritten by the job
  output-file: file:target/persons.txt
```

## Testing the Job

`SpringBatchApplicationTests` works in a JUnit temporary folder: the `@DynamicPropertySource` method points the input folder and the output file there. Before the test, `copyInputFiles()` copies the two CSV files from `src/test/resources/csv` to the input folder, and adds a file that is not a CSV file.

The test checks that the job completed, that the output file contains the eight persons of both files, and that the tasklet deleted the CSV files but left the other file alone.

```java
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
```

A tasklet is a plain Java object too. `FileDeletingTaskletTests` calls `execute()` directly: it passes `null` for the `StepContribution` and the `ChunkContext`, which our tasklet doesn't use, and checks that the tasklet throws an exception when the folder doesn't exist.

```java
  @Test
  void failsWhenTheFolderDoesNotExist() {
    FileDeletingTasklet tasklet = new FileDeletingTasklet(inputDir.resolve("missing"), "*.csv");

    assertThatThrownBy(() -> tasklet.execute(null, null))
        .isInstanceOf(UncheckedIOException.class)
        .hasCauseInstanceOf(NoSuchFileException.class);
  }
```

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

## Running the Job

Package the application, copy the example files to the input folder, and run the job:

```bash
./mvnw package
mkdir -p target/inputs
cp src/test/resources/csv/*.csv target/inputs/
java -jar target/spring-batch-tasklet-0.0.1-SNAPSHOT.jar
```

The first step converts the persons of `persons1.csv` and then those of `persons2.csv`, the second step deletes both files:

```text
2026-12-16T18:15:24.384+01:00  INFO 7404 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{}]
2026-12-16T18:15:24.388+01:00  INFO 7404 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [capitalizeNamesStep]
2026-12-16T18:15:24.417+01:00  INFO 7404 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Jessica, lastName=Doe]' into 'Person[firstName=JESSICA, lastName=DOE]'
...
2026-12-16T18:15:24.418+01:00  INFO 7404 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Joe, lastName=Doe]' into 'Person[firstName=JOE, lastName=DOE]'
2026-12-16T18:15:24.421+01:00  INFO 7404 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [capitalizeNamesStep] executed in 33ms
2026-12-16T18:15:24.422+01:00  INFO 7404 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [deleteFilesStep]
2026-12-16T18:15:24.425+01:00  INFO 7404 --- [           main] c.c.batch.FileDeletingTasklet            : deleted 'persons1.csv'
2026-12-16T18:15:24.426+01:00  INFO 7404 --- [           main] c.c.batch.FileDeletingTasklet            : deleted 'persons2.csv'
2026-12-16T18:15:24.426+01:00  INFO 7404 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [deleteFilesStep] executed in 5ms
2026-12-16T18:15:24.427+01:00  INFO 7404 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{}] and the following status: [COMPLETED] in 39ms
```

Run the job a second time, and the first step fails: the input folder is empty now. The job fails with it, so the application exits with a non-zero exit code.

```text
2026-12-16T18:16:51.221+01:00 ERROR 9872 --- [           main] o.s.batch.core.step.AbstractStep         : Encountered an error executing step capitalizeNamesStep in job capitalizeNamesJob

java.lang.IllegalStateException: No resources to read. Set strict=false if this is not an error condition.
...
2026-12-16T18:16:51.224+01:00  INFO 9872 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{}] and the following status: [FAILED] in 15ms
```

## Summary

You added a tasklet step that cleans up the input files after a chunk-oriented step read them all with a `MultiResourceItemReader`, and made the reader step scoped, so that it finds the files that exist when the step starts.

Next: store the metadata of every run in a database, in the [Spring Batch Embedded Database Example](../spring-batch-embedded-database/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

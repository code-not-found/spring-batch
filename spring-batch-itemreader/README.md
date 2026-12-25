# Spring Batch ItemReader Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-itemreader/)._

This guide walks you through the process of building a [Spring Batch](https://spring.io/projects/spring-batch) `FlatFileItemReader` from its parts, to read a CSV file with a header line, with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application with a batch job that reads persons from a CSV file, skips the header line, converts the names to upper case and writes the persons to a text file. One test runs the reader on its own, without Spring, and another one runs the whole job.

## What You Need

* About 7 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the job keeps its state in memory, so you don't need a database.

This tutorial builds on the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md). The `pom.xml`, the application class and the processor are the same, only the reader is new.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## How a FlatFileItemReader Works

A [`FlatFileItemReader`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-reader.html) reads a file line by line and hands every line to a `LineMapper`, which turns it into an item. The usual `LineMapper` is the `DefaultLineMapper`, which works in two steps:

1. A [`LineTokenizer`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-reader.html#lineTokenizer) splits the line into fields, and returns them as a [`FieldSet`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/field-set.html). The `DelimitedLineTokenizer` splits on a delimiter, the `FixedLengthTokenizer` on column positions.
2. A [`FieldSetMapper`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-reader.html#fieldSetMapper) turns the `FieldSet` into an item.

```mermaid
flowchart TD
    A[persons.csv] -->|line| B[FlatFileItemReader]
    B -->|line| C[DelimitedLineTokenizer]
    C -->|FieldSet| D[PersonFieldSetMapper]
    D -->|Person| B
    B -->|Person| E[PersonNameProcessor]
```

The `FlatFileItemReaderBuilder` that we used in the previous tutorials creates exactly these objects: `delimited()` creates a `DelimitedLineTokenizer` and `targetType()` picks a `FieldSetMapper` for the type. Building them yourself gives you full control over every part.

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-itemreader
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
            └── PersonItemReaderTests.java
```

## The Input File

The input file `src/main/resources/csv/persons.csv` starts with a header line that names the columns, and has a space after every comma:

```text
First Name, Last Name
Jack, Doe
Jake, Doe
Jane, Doe
Jasmin, Doe
Jennifer, Doe
Jessica, Doe
Joe, Doe
John, Doe
Josh, Doe
Julia, Doe
```

Both need some extra work from the reader: the header is not a person, and the spaces are not part of the names.

## Mapping the Fields

`PersonFieldSetMapper` turns a `FieldSet` into a `Person`. A `FieldSet` gives access to the fields by index or by name (the names we give the tokenizer), and converts them with methods such as `readInt()`, `readDate()` and `readBigDecimal()`.

`readString()` removes the spaces around a value. That is the reason for our own mapper: the `RecordFieldSetMapper` that `targetType()` uses for a record passes the values as they are, so the last name would be `" Doe"`.

```java
package com.codenotfound.batch;

import org.springframework.batch.infrastructure.item.file.mapping.FieldSetMapper;
import org.springframework.batch.infrastructure.item.file.transform.FieldSet;

import com.codenotfound.model.Person;

public class PersonFieldSetMapper implements FieldSetMapper<Person> {

  @Override
  public Person mapFieldSet(FieldSet fieldSet) {
    // readString() removes the spaces around a value, readRawString() keeps them
    return new Person(fieldSet.readString("firstName"), fieldSet.readString("lastName"));
  }
}
```

## Building the Reader

The `reader` bean in `ConvertNamesJobConfig` puts the parts together:

* The `DelimitedLineTokenizer` splits a line on commas, its default delimiter (pass another one to the constructor or to `setDelimiter()`). `setNames()` names the fields in the order they appear in the line.
* The `DefaultLineMapper` combines the tokenizer and our `PersonFieldSetMapper`.
* The `FlatFileItemReader` gets the input file and the line mapper in its constructor. The name is the key under which the reader saves its position in the job repository, so that a restarted job continues where it stopped.
* `setLinesToSkip(1)` skips the header. Without it, the header would become a person called `First Name Last Name`.
* The skipped lines callback is called with every skipped line. We log it, but you could also use it to check the header, or to copy it to the output file.

```java
  @Bean
  public FlatFileItemReader<Person> reader(@Value("${app.input-file}") Resource inputFile) {
    // splits a line into fields: on a comma, the default delimiter
    DelimitedLineTokenizer lineTokenizer = new DelimitedLineTokenizer();
    lineTokenizer.setNames("firstName", "lastName");

    // turns a line into a Person: first the tokenizer, then the field set mapper
    DefaultLineMapper<Person> lineMapper = new DefaultLineMapper<>();
    lineMapper.setLineTokenizer(lineTokenizer);
    lineMapper.setFieldSetMapper(new PersonFieldSetMapper());

    FlatFileItemReader<Person> reader = new FlatFileItemReader<>(inputFile, lineMapper);
    reader.setName("personItemReader");
    // the first line is a header, not a person
    reader.setLinesToSkip(1);
    reader.setSkippedLinesCallback(line -> LOGGER.info("skipping header '{}'", line));

    return reader;
  }
```

> [!TIP]
> The builder can do the same: `new FlatFileItemReaderBuilder<Person>().name("personItemReader").resource(inputFile).linesToSkip(1).delimited().names("firstName", "lastName").fieldSetMapper(new PersonFieldSetMapper()).build()`.

The rest of `ConvertNamesJobConfig` is the job of the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md): one chunk-oriented step that reads the persons, converts the names to upper case with the `PersonNameProcessor`, and writes them as delimited lines.

```java
package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.infrastructure.item.file.mapping.DefaultLineMapper;
import org.springframework.batch.infrastructure.item.file.transform.DelimitedLineTokenizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;

import com.codenotfound.model.Person;

@Configuration
public class ConvertNamesJobConfig {

  private static final Logger LOGGER = LoggerFactory.getLogger(ConvertNamesJobConfig.class);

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
```

## Testing the Reader

An `ItemReader` is a plain Java object, so you can test it without Spring. `PersonItemReaderTests` creates the reader with the `reader()` method of our configuration class, and does what the step does:

1. `open()` opens the file and skips the header. The `ExecutionContext` is where the reader saves its position; an empty one means: start at the beginning.
2. `read()` returns the next person, and `null` at the end of the file.
3. `close()` closes the file.

```java
package com.codenotfound.batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.core.io.ClassPathResource;

import com.codenotfound.model.Person;

class PersonItemReaderTests {

  @Test
  void readsAllPersonsWithoutTheHeader() throws Exception {
    FlatFileItemReader<Person> reader =
        new ConvertNamesJobConfig().reader(new ClassPathResource("csv/persons.csv"));

    List<Person> persons = new ArrayList<>();
    reader.open(new ExecutionContext());
    try {
      Person person;
      while ((person = reader.read()) != null) {
        persons.add(person);
      }
    } finally {
      reader.close();
    }

    assertThat(persons).hasSize(10)
        .startsWith(new Person("Jack", "Doe"))
        .endsWith(new Person("Julia", "Doe"));
  }
}
```

The test compares with `new Person("Jack", "Doe")`, without spaces: a record's `equals()` compares all its fields, so the test fails if the mapper doesn't remove the spaces.

`SpringBatchApplicationTests` runs the whole job, as in the previous tutorials, and checks the output file:

```java
  @Test
  void convertNamesJob() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();

    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(Files.readAllLines(outputDir.resolve("persons.txt")))
        .hasSize(10).startsWith("JACK, DOE", "JAKE, DOE").endsWith("JULIA, DOE");
  }
```

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

The output of the job test shows the skipped header, followed by the ten persons:

```text
2026-12-16T18:10:55.873+01:00  INFO 12076 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=convertNamesJob]] launched with the following parameters: [{JobParameter{name='batch.random', value=-6619875592300328891, type=class java.lang.Long, identifying=true}}]
2026-12-16T18:10:55.876+01:00  INFO 12076 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [convertNamesStep]
2026-12-16T18:10:55.878+01:00  INFO 12076 --- [           main] c.c.batch.ConvertNamesJobConfig          : skipping header 'First Name, Last Name'
2026-12-16T18:10:55.895+01:00  INFO 12076 --- [           main] c.c.batch.PersonNameProcessor            : converting 'Person[firstName=Jack, lastName=Doe]' into 'Person[firstName=JACK, lastName=DOE]'
2026-12-16T18:10:55.897+01:00  INFO 12076 --- [           main] c.c.batch.PersonNameProcessor            : converting 'Person[firstName=Jake, lastName=Doe]' into 'Person[firstName=JAKE, lastName=DOE]'
...
2026-12-16T18:10:55.900+01:00  INFO 12076 --- [           main] c.c.batch.PersonNameProcessor            : converting 'Person[firstName=Julia, lastName=Doe]' into 'Person[firstName=JULIA, lastName=DOE]'
2026-12-16T18:10:55.905+01:00  INFO 12076 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [convertNamesStep] executed in 28ms
2026-12-16T18:10:55.906+01:00  INFO 12076 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=convertNamesJob]] completed with the following parameters: [{JobParameter{name='batch.random', value=-6619875592300328891, type=class java.lang.Long, identifying=true}}] and the following status: [COMPLETED] in 31ms
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.666 s -- in com.codenotfound.SpringBatchApplicationTests
```

## Running the Job

Package the application and run it:

```bash
./mvnw package
java -jar target/spring-batch-itemreader-0.0.1-SNAPSHOT.jar
```

The persons are in `target/persons.txt`, without the header:

```text
JACK, DOE
JAKE, DOE
JANE, DOE
JASMIN, DOE
JENNIFER, DOE
JESSICA, DOE
JOE, DOE
JOHN, DOE
JOSH, DOE
JULIA, DOE
```

## Summary

You built a `FlatFileItemReader` from a `DelimitedLineTokenizer`, a `DefaultLineMapper` and your own `FieldSetMapper`, skipped the header line of the input file, and tested the reader on its own.

Next: do the same for the other side, and build a `FlatFileItemWriter` from its parts, in the [Spring Batch ItemWriter Example](../spring-batch-itemwriter/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

# Spring Batch Capitalize Names Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-capitalize-names/)._

This guide walks you through the process of creating a [Spring Batch](https://spring.io/projects/spring-batch) job that converts records from one form into another, and writes them as delimited lines, with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application with a batch job that reads persons from a CSV file, converts their first and last names to upper case, and writes the converted persons to a text file, with a comma and a space between the names. A test runs the job and checks the content of the file it wrote.

## What You Need

* About 5 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the job keeps its state in memory, so you don't need a database.

This tutorial builds on the [Spring Batch Hello World Example](../spring-batch-hello-world/README.md), which explains the `pom.xml`, the building blocks of a job, the reader and the test. Only what is new is explained here. Several of the next tutorials start from this job.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-capitalize-names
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
    │   │   │   └── PersonItemProcessor.java
    │   │   └── model
    │   │       └── Person.java
    │   └── resources
    │       ├── application.yml
    │       └── csv
    │           └── persons.csv
    └── test/java/com/codenotfound
        └── SpringBatchApplicationTests.java
```

The `pom.xml`, the `SpringBatchApplication` class, the `Person` record and the input file are the same as in the [Spring Batch Hello World Example](../spring-batch-hello-world/README.md):

```java
package com.codenotfound.model;

public record Person(String firstName, String lastName) {
}
```

## Converting the Items

In the Hello World example, the processor turned a `Person` into a `String`. An `ItemProcessor` can just as well return an item of the same type: `PersonItemProcessor` is an `ItemProcessor<Person, Person>` that returns a new `Person` with the names in upper case. A record can't be changed, so the processor creates a new one instead of changing the person it received.

```java
package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import com.codenotfound.model.Person;

public class PersonItemProcessor implements ItemProcessor<Person, Person> {

  private static final Logger LOGGER = LoggerFactory.getLogger(PersonItemProcessor.class);

  @Override
  public Person process(Person person) {
    Person result = new Person(person.firstName().toUpperCase(), person.lastName().toUpperCase());

    LOGGER.info("converting '{}' into '{}'", person, result);
    return result;
  }
}
```

> [!TIP]
> An `ItemProcessor` can also filter items: when `process()` returns `null`, the item is not passed to the writer.

## Configuring the Job

`CapitalizeNamesJobConfig` defines the `capitalizeNamesJob` with one `capitalizeNamesStep`. Compared to the Hello World job, two things changed:

* The step reads and writes `Person` items: `<Person, Person>chunk(10)`.
* The writer turns a `Person` into a line. `delimited()` makes it write the fields of an item with a delimiter between them, `delimiter(", ")` sets that delimiter (a comma by default), and `names()` lists the fields to write, in that order.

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
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;

import com.codenotfound.model.Person;

@Configuration
public class CapitalizeNamesJobConfig {

  @Bean
  public Job capitalizeNamesJob(JobRepository jobRepository, Step capitalizeNamesStep) {
    return new JobBuilder("capitalizeNamesJob", jobRepository)
        .start(capitalizeNamesStep)
        .build();
  }

  @Bean
  public Step capitalizeNamesStep(JobRepository jobRepository, FlatFileItemReader<Person> reader,
      PersonItemProcessor processor, FlatFileItemWriter<Person> writer) {
    return new StepBuilder("capitalizeNamesStep", jobRepository)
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
}
```

The reader and the writer are each other's mirror image: the reader splits a line into named fields and maps them to a `Person`, the writer extracts named fields from a `Person` and joins them into a line. The [Spring Batch ItemReader Example](../spring-batch-itemreader/README.md) and the [Spring Batch ItemWriter Example](../spring-batch-itemwriter/README.md) show the parts the builders put together.

The `application.yml` file sets the input and output file, as in the Hello World example:

```yaml
app:
  # the CSV file with the persons to convert
  input-file: classpath:csv/persons.csv
  # the file the converted persons are written to, created or overwritten by the job
  output-file: file:target/persons.txt

logging:
  level:
    root: WARN
    com.codenotfound: INFO
    org.springframework.batch: INFO
```

## Testing the Job

`SpringBatchApplicationTests` runs the job with `JobOperatorTestUtils`, with the output file in a JUnit temporary folder, and checks that every person was written in upper case, with a comma and a space between the names:

```java
  @Test
  void capitalizeNamesJob() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();

    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(Files.readAllLines(outputDir.resolve("persons.txt")))
        .containsExactly("JOHN, DOE", "JANE, DOE");
  }
```

Run the test with the following command in the project folder:

```bash
./mvnw test
```

The processor logs every person it converts:

```text
2026-12-16T18:08:59.635+01:00  INFO 880 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{JobParameter{name='batch.random', value=-8313202570196758563, type=class java.lang.Long, identifying=true}}]
2026-12-16T18:08:59.639+01:00  INFO 880 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [capitalizeNamesStep]
2026-12-16T18:08:59.657+01:00  INFO 880 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=John, lastName=Doe]' into 'Person[firstName=JOHN, lastName=DOE]'
2026-12-16T18:08:59.659+01:00  INFO 880 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Jane, lastName=Doe]' into 'Person[firstName=JANE, lastName=DOE]'
2026-12-16T18:08:59.663+01:00  INFO 880 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [capitalizeNamesStep] executed in 25ms
2026-12-16T18:08:59.665+01:00  INFO 880 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{JobParameter{name='batch.random', value=-8313202570196758563, type=class java.lang.Long, identifying=true}}] and the following status: [COMPLETED] in 27ms
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.693 s -- in com.codenotfound.SpringBatchApplicationTests
```

## Running the Job

Package the application and run it:

```bash
./mvnw package
java -jar target/spring-batch-capitalize-names-0.0.1-SNAPSHOT.jar
```

The converted persons are in `target/persons.txt`:

```text
JOHN, DOE
JANE, DOE
```

## Summary

You created a Spring Batch job whose processor converts every item into a new item of the same type, and whose writer writes the fields of every item as a delimited line.

Next: see what the `FlatFileItemReaderBuilder` builds for you, and read a file with a header line, in the [Spring Batch ItemReader Example](../spring-batch-itemreader/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

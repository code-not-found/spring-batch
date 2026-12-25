# Spring Batch Hello World Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-hello-world/)._

This guide walks you through the process of creating a [Spring Batch](https://spring.io/projects/spring-batch) _Hello World_ job with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application with a batch job that reads a person's first and last name from a CSV file, turns every person into a greeting and writes the greetings to a text file. A test runs the job and checks the content of the file it wrote.

## What You Need

* About 10 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the job keeps its state in memory, so you don't need a database.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## How Spring Batch Works

Spring Batch has a small set of [building blocks](https://docs.spring.io/spring-batch/reference/domain.html):

* A `Job` encapsulates an entire batch process. It consists of one or more steps.
* A `Step` is an independent phase of a job. Most steps are _chunk oriented_: an `ItemReader` reads the items one by one, an `ItemProcessor` processes each item, and once a chunk of items is complete, an `ItemWriter` writes them all at once.
* The `JobOperator` starts (and stops and restarts) jobs.
* The `JobRepository` stores metadata about every run of a job: when it started, its status, how many items each step read and wrote.

```mermaid
flowchart TD
    A[JobOperator] -->|starts| B[helloWorldJob]
    B --> C[helloWorldStep]
    C --> D[ItemReader: persons.csv]
    D -->|Person| E[ItemProcessor]
    E -->|greeting| F[ItemWriter: greetings.txt]
    A -.->|records the run| G[(JobRepository)]
    C -.->|records the step| G
```

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-hello-world
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── SpringBatchApplication.java
    │   │   ├── batch
    │   │   │   ├── HelloWorldJobConfig.java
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

## Maven Setup

Let's use [Spring Initializr](https://start.spring.io/) to generate our Maven project. The below link opens Spring Initializr with all the options of this example already filled in. The only dependency selected is **Spring Batch**.

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.0&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-batch-hello-world&name=spring-batch-hello-world&description=Spring%20Batch%20Hello%20World%20Example&packageName=com.codenotfound&dependencies=batch)**

Click **Generate** to download the project. The `pom.xml` inherits its dependency and plugin versions from `spring-boot-starter-parent`:

* `spring-boot-starter-batch` brings in Spring Batch and its Spring Boot auto-configuration, with a job repository that keeps nothing. To store the job metadata in a database, you would use `spring-boot-starter-batch-jdbc` instead.
* `spring-boot-starter-batch-test` brings JUnit, AssertJ, the Spring Boot test support and `spring-batch-test`, the Spring Batch test utilities.
* The `spring-boot-maven-plugin` packages the application as one executable JAR and adds the `spring-boot:run` goal.
* The `quiet-tests` profile hides JVM warnings in the test output on Java 24 and later. They come from the Mockito agent that `spring-boot-starter-test` loads, not from our code.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath /> <!-- lookup parent from repository -->
  </parent>

  <groupId>com.codenotfound</groupId>
  <artifactId>spring-batch-hello-world</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-batch-hello-world</name>
  <description>Spring Batch Hello World Example</description>
  <url>https://github.com/code-not-found/spring-batch/tree/master/spring-batch-hello-world</url>

  <properties>
    <java.version>25</java.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch</artifactId>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>

  <profiles>
    <profile>
      <!-- hides JVM warnings in the test output that are not caused by our code: the Mockito agent
        being loaded dynamically and the class data sharing warning it causes -->
      <id>quiet-tests</id>
      <activation>
        <jdk>[24,)</jdk>
      </activation>
      <properties>
        <argLine>-Xshare:off -XX:+EnableDynamicAgentLoading</argLine>
      </properties>
    </profile>
  </profiles>

</project>
```

## The Spring Boot Application

`SpringBatchApplication` starts the application. Spring Boot runs our job (the only `Job` bean) when the application starts, and then the application stops: there is nothing left to do.

`SpringApplication.exit()` turns the outcome of the job into an exit code, so a scheduler or a script that starts the application knows whether the job succeeded: `0` when it completed, another value (`5` in our test with a missing input file) when it failed. `System.exit()` hands that code to the operating system.

```java
package com.codenotfound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringBatchApplication {

  public static void main(String[] args) {
    System.exit(SpringApplication.exit(SpringApplication.run(SpringBatchApplication.class, args)));
  }
}
```

## The Input File and the Model

The input file `src/main/resources/csv/persons.csv` contains one person per line, with a comma between the first and the last name:

```text
John,Doe
Jane,Doe
```

Spring Batch maps every line to a `Person`. A Java record is all we need: Spring Batch passes the fields of a line to the record's constructor, in the order of the names we give the reader.

> [!NOTE]
> The fields are passed as they are, spaces included. With a space after the comma (`John, Doe`) the last name would be `" Doe"`, and the greeting would contain two spaces.

```java
package com.codenotfound.model;

public record Person(String firstName, String lastName) {
}
```

## Processing the Data

An [`ItemProcessor`](https://docs.spring.io/spring-batch/reference/processor.html) transforms an item that was read into the item to write. Our `PersonItemProcessor` turns a `Person` into a greeting `String`, and logs what it did.

```java
package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import com.codenotfound.model.Person;

public class PersonItemProcessor implements ItemProcessor<Person, String> {

  private static final Logger LOGGER = LoggerFactory.getLogger(PersonItemProcessor.class);

  @Override
  public String process(Person person) {
    String greeting = "Hello " + person.firstName() + " " + person.lastName() + "!";

    LOGGER.info("converting '{}' into '{}'", person, greeting);
    return greeting;
  }
}
```

## Configuring the Job

The `HelloWorldJobConfig` class defines the job and everything it needs as beans:

* `helloWorldJob` is the job. The [`JobBuilder`](https://docs.spring.io/spring-batch/reference/job/configuring-job.html) gets the job's name and the `JobRepository` in which every run is recorded, and the job starts with (and only has) `helloWorldStep`.
* `helloWorldStep` is a [chunk-oriented step](https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing.html). `chunk(10)` sets the chunk size: the step reads and processes up to 10 items, then writes them in one go. The type parameters say that the step reads `Person` items and writes `String` items.
* `reader` is a [`FlatFileItemReader`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-reader.html) that reads the input file line by line. `delimited()` splits a line on commas, `names()` names the fields and `targetType()` maps them to a `Person`. The name of the reader is used as the key of its state (the current line) in the job repository.
* `processor` is our `PersonItemProcessor`.
* `writer` is a [`FlatFileItemWriter`](https://docs.spring.io/spring-batch/reference/readers-and-writers/flat-files/file-item-writer.html) that writes one line per item. The `lineAggregator` turns an item into a line: our items are already the greetings, so the lambda returns them as they are.

The input and output files are not hard-coded: Spring injects them from the `app.input-file` and `app.output-file` properties as a `Resource` and a `WritableResource`.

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
public class HelloWorldJobConfig {

  @Bean
  public Job helloWorldJob(JobRepository jobRepository, Step helloWorldStep) {
    return new JobBuilder("helloWorldJob", jobRepository)
        .start(helloWorldStep)
        .build();
  }

  @Bean
  public Step helloWorldStep(JobRepository jobRepository, FlatFileItemReader<Person> reader,
      PersonItemProcessor processor, FlatFileItemWriter<String> writer) {
    return new StepBuilder("helloWorldStep", jobRepository)
        .<Person, String>chunk(10)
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
  public FlatFileItemWriter<String> writer(@Value("${app.output-file}") WritableResource outputFile) {
    return new FlatFileItemWriterBuilder<String>()
        .name("greetingItemWriter")
        .resource(outputFile)
        .lineAggregator(greeting -> greeting)
        .build();
  }
}
```

We didn't configure a `JobRepository` or a `JobOperator` ourselves. Spring Boot's batch auto-configuration provides them:

| Bean | Used by | Configured by |
| --- | --- | --- |
| `JobRepository` | the job and the step, to record every run | nothing to configure: it is a `ResourcelessJobRepository`, which keeps no history |
| `JobOperator` | Spring Boot at startup, and the test | `spring.batch.job.enabled` (run the job at startup, `true` by default) and `spring.batch.job.name` (which job to run when there is more than one) |

The `ResourcelessJobRepository` is the [default since Spring Batch 6](https://docs.spring.io/spring-batch/reference/6.0/whatsnew.html): it is fast and needs no database, but it remembers nothing between runs, so you can't restart a failed job where it stopped. The [Spring Batch Embedded Database Example](../spring-batch-embedded-database/README.md) stores the metadata in a database instead.

The `application.yml` file sets our own properties and the log levels:

* `app.input-file` is the CSV file to read. The `classpath:` prefix loads it from `src/main/resources`.
* `app.output-file` is the file to write. The `file:` prefix makes it a file on disk, relative to the folder the application runs in. The writer creates the file, and overwrites it if it exists.
* `logging.level` hides everything below `WARN`, except the log lines of our own code and of Spring Batch, which logs every job and step it runs.

```yaml
app:
  # the CSV file with the persons to greet
  input-file: classpath:csv/persons.csv
  # the file the greetings are written to, created or overwritten by the job
  output-file: file:target/greetings.txt

logging:
  level:
    root: WARN
    com.codenotfound: INFO
    org.springframework.batch: INFO
```

## Testing the Job

`SpringBatchApplicationTests` starts the application with `@SpringBootTest` and runs the job:

* `spring.batch.job.enabled=false` stops Spring Boot from running the job when the test starts the application: the test runs it itself.
* [`@SpringBatchTest`](https://docs.spring.io/spring-batch/reference/testing.html) adds a `JobOperatorTestUtils` bean. It knows our job (the only `Job` in the application), and `startJob()` runs it with a unique random parameter, so every call is a new run.
* The `@DynamicPropertySource` method points `app.output-file` to a file in a JUnit temporary folder, which JUnit deletes after the test.
* The test checks that the job completed and that the file contains a greeting for each person.

```java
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
    registry.add("app.output-file", () -> outputDir.resolve("greetings.txt").toUri().toString());
  }

  @Test
  void helloWorldJob() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();

    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(Files.readAllLines(outputDir.resolve("greetings.txt")))
        .containsExactly("Hello John Doe!", "Hello Jane Doe!");
  }
}
```

Run the test with the following command in the project folder:

```bash
./mvnw test
```

Spring Batch logs the start and the end of the job and the step, and our processor logs every person it converts:

```text
2026-12-16T18:05:59.126+01:00  INFO 10960 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=helloWorldJob]] launched with the following parameters: [{JobParameter{name='batch.random', value=-6652713460066907737, type=class java.lang.Long, identifying=true}}]
2026-12-16T18:05:59.130+01:00  INFO 10960 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [helloWorldStep]
2026-12-16T18:05:59.149+01:00  INFO 10960 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=John, lastName=Doe]' into 'Hello John Doe!'
2026-12-16T18:05:59.151+01:00  INFO 10960 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Jane, lastName=Doe]' into 'Hello Jane Doe!'
2026-12-16T18:05:59.154+01:00  INFO 10960 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [helloWorldStep] executed in 24ms
2026-12-16T18:05:59.156+01:00  INFO 10960 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=helloWorldJob]] completed with the following parameters: [{JobParameter{name='batch.random', value=-6652713460066907737, type=class java.lang.Long, identifying=true}}] and the following status: [COMPLETED] in 27ms
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.796 s -- in com.codenotfound.SpringBatchApplicationTests
```

## Running the Job

Package the application and run it:

```bash
./mvnw package
java -jar target/spring-batch-hello-world-0.0.1-SNAPSHOT.jar
```

Spring Boot runs the job without parameters (`[{}]`), and the application stops when the job is done:

```text
2026-12-16T18:06:09.727+01:00  INFO 13680 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=helloWorldJob]] launched with the following parameters: [{}]
2026-12-16T18:06:09.731+01:00  INFO 13680 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [helloWorldStep]
2026-12-16T18:06:09.746+01:00  INFO 13680 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=John, lastName=Doe]' into 'Hello John Doe!'
2026-12-16T18:06:09.747+01:00  INFO 13680 --- [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Jane, lastName=Doe]' into 'Hello Jane Doe!'
2026-12-16T18:06:09.750+01:00  INFO 13680 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [helloWorldStep] executed in 19ms
2026-12-16T18:06:09.752+01:00  INFO 13680 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=helloWorldJob]] completed with the following parameters: [{}] and the following status: [COMPLETED] in 22ms
```

The greetings are in `target/greetings.txt`:

```text
Hello John Doe!
Hello Jane Doe!
```

Spring Boot turns command line arguments that start with `--` into properties, so you can greet the persons of another file without changing the code:

```bash
java -jar target/spring-batch-hello-world-0.0.1-SNAPSHOT.jar --app.input-file=file:other-persons.csv
```

## Summary

You created a Spring Batch job with one chunk-oriented step that reads a CSV file, processes every line and writes the result to a file, ran it from a test with `JobOperatorTestUtils`, and ran it as a Spring Boot application.

Next: convert the persons into other persons instead of strings, and write them as delimited lines, in the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

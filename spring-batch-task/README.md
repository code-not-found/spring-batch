# Spring Batch Task Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-task/)._

This guide walks you through the process of running a [Spring Batch](https://spring.io/projects/spring-batch) job as a [Spring Cloud Task](https://spring.io/projects/spring-cloud-task): a short-lived application that records every run, with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application that runs a batch job and stops. Spring Cloud Task records every run of the application in a database: when it started and ended, its exit code, and the job executions it ran. A listener logs the start and end of the task. The tests read the task record of a run, and check that a run whose job fails ends with an error.

## What You Need

* About 10 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the H2 database runs inside the application.

This tutorial builds on the [Spring Batch Embedded Database Example](../spring-batch-embedded-database/README.md), which explains the JDBC job repository in the embedded H2 database. The job is the one of the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md).

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## What is Spring Cloud Task?

A batch job usually runs in an application that starts, does its work and stops, as in most of the previous tutorials. Spring Cloud Task makes such a short-lived application a **task**, and records every run in [a few tables](https://docs.spring.io/spring-cloud-task/reference/appendix-task-repository-schema.html) in the same database as the Spring Batch metadata:

| Table | Contains |
| --- | --- |
| `TASK_EXECUTION` | a row per run of the application: task name, start and end time, exit code, exit message and error message |
| `TASK_EXECUTION_PARAMS` | the command line arguments of every run |
| `TASK_TASK_BATCH` | which job executions a task execution ran |

Spring Batch records the job; Spring Cloud Task records the application around it. A tool that schedules and monitors applications can then see every run in one place, including the runs that failed before the job even started.

```mermaid
flowchart TD
    A[java -jar] --> B[task execution starts]
    B -.->|TASK_EXECUTION| E[(H2 database)]
    B --> C[capitalizeNamesJob]
    C -.->|BATCH_* and TASK_TASK_BATCH| E
    C --> D[task execution ends with an exit code]
    D -.->|TASK_EXECUTION| E
```

> [!NOTE]
> The old version of this tutorial, the Spring Batch Admin Example, ran the task from a [Spring Cloud Data Flow](https://github.com/spring-attic/spring-cloud-dataflow) server, which showed the tasks and jobs in a web UI. The open source Spring Cloud Data Flow project is archived: its last release is 2.11.5 (September 2024), which runs on Spring Boot 2.7, so this version leaves it out. The old code is still under the [`legacy` tag](https://github.com/code-not-found/spring-batch/tree/legacy/spring-batch-admin).

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Cloud Task 5.1 (managed by Spring Cloud 2026.0)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-task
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
    │   │   │   ├── PersonItemProcessor.java
    │   │   │   ├── TaskConfig.java
    │   │   │   └── TaskExecutionLogger.java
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

In [Spring Initializr](https://start.spring.io/), select **Spring Batch JDBC**, **Task** and **H2 Database**:

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.0&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-batch-task&name=spring-batch-task&description=Spring%20Batch%20Task%20Example&packageName=com.codenotfound&dependencies=batch-jdbc,cloud-task,h2)**

* `spring-cloud-starter-task` brings in Spring Cloud Task, with its Spring Batch integration.
* Spring Cloud is not part of Spring Boot: the `spring-cloud-dependencies` BOM in `dependencyManagement` manages the versions of the Spring Cloud projects. Its version, the Spring Cloud release train, is set in the `spring-cloud.version` property. Each release train works with specific Spring Boot versions: 2026.0 with Spring Boot 4.2.
* `spring-boot-starter-batch-jdbc` and `h2` store the Spring Batch metadata and the task executions in an embedded H2 database. As in the [Spring Batch Embedded Database Example](../spring-batch-embedded-database/README.md), we leave out the `spring-boot-h2console` that Spring Initializr adds.

```xml
  <properties>
    <java.version>25</java.version>
    <spring-cloud.version>2026.0.0</spring-cloud.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch-jdbc</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.cloud</groupId>
      <artifactId>spring-cloud-starter-task</artifactId>
    </dependency>
    <dependency>
      <groupId>com.h2database</groupId>
      <artifactId>h2</artifactId>
      <scope>runtime</scope>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch-jdbc-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <dependencyManagement>
    <dependencies>
      <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-dependencies</artifactId>
        <version>${spring-cloud.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
    </dependencies>
  </dependencyManagement>
```

## Making the Application a Task

[`@EnableTask`](https://docs.spring.io/spring-cloud-task/reference/features.html#features-lifecycle) turns the application into a task. Spring Cloud Task's auto-configuration creates the task repository either way, but only `@EnableTask` adds the listener that records the start and end of the application: without it, the `TASK_EXECUTION` table stays empty.

The task starts when the application context has started, before Spring Boot runs the job, and it ends when the application has run: with exit code 0, or with exit code 1 when the application fails. As in the [Spring Batch Hello World Example](../spring-batch-hello-world/README.md), `System.exit()` hands the exit code of the application to the operating system.

```java
package com.codenotfound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.task.configuration.EnableTask;

@SpringBootApplication
@EnableTask
public class SpringBatchApplication {

  public static void main(String[] args) {
    System.exit(SpringApplication.exit(SpringApplication.run(SpringBatchApplication.class, args)));
  }
}
```

The task needs no other code. With Spring Batch on the classpath, Spring Cloud Task adds a listener to every job, which stores the link between the task execution and the job execution in the `TASK_TASK_BATCH` table (`spring.cloud.task.batch.listener.enabled`, `true` by default).

## Listening to the Task

Spring Cloud Task calls the methods annotated with [`@BeforeTask`, `@AfterTask` and `@FailedTask`](https://docs.spring.io/spring-cloud-task/reference/features.html#features-task-execution-listener) when the task starts, ends and fails. Each one gets the `TaskExecution`, the Java version of the row in `TASK_EXECUTION`. Our `TaskExecutionLogger` logs the start and the exit code of the task. The database disappears when the application stops, so the log shows us what Spring Cloud Task recorded.

```java
package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.task.listener.annotation.AfterTask;
import org.springframework.cloud.task.listener.annotation.BeforeTask;
import org.springframework.cloud.task.repository.TaskExecution;
import org.springframework.stereotype.Component;

@Component
public class TaskExecutionLogger {

  private static final Logger LOGGER = LoggerFactory.getLogger(TaskExecutionLogger.class);

  @BeforeTask
  public void beforeTask(TaskExecution taskExecution) {
    LOGGER.info("task '{}' started, execution id {}", taskExecution.getTaskName(),
        taskExecution.getExecutionId());
  }

  @AfterTask
  public void afterTask(TaskExecution taskExecution) {
    LOGGER.info("task '{}' ended with exit code {}", taskExecution.getTaskName(),
        taskExecution.getExitCode());
  }
}
```

## Failing the Task When the Job Fails

By default, a task that runs a job [records exit code 0, whatever the outcome of the job](https://docs.spring.io/spring-cloud-task/reference/batch.html#batch-failures-and-tasks): the application itself didn't fail. We tried it: with a missing input file, the job failed and the application exited with code 5, but the task said `ended with exit code 0`.

`spring.cloud.task.batch.fail-on-job-failure: true` fixes that: Spring Cloud Task then runs the jobs with its own `ApplicationRunner`, instead of Spring Boot's, and ends the task with exit code 1 when a job fails.

That runner needs a `JobRegistry` bean, and Spring Boot 4 no longer creates one: Spring Batch 6 made the registry optional. Without it, the application doesn't start ("required a bean of type 'org.springframework.batch.core.configuration.JobRegistry' that could not be found"). `TaskConfig` provides one. A `MapJobRegistry` finds and registers all `Job` beans of the application by itself. This is reported as [spring-cloud-task#1055](https://github.com/spring-cloud/spring-cloud-task/issues/1055): once a Spring Cloud Task release fixes it, the bean is no longer needed.

```java
package com.codenotfound.batch;

import org.springframework.batch.core.configuration.JobRegistry;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TaskConfig {

  // Spring Cloud Task needs a JobRegistry for spring.cloud.task.batch.fail-on-job-failure, and
  // Spring Boot 4 no longer creates one: a MapJobRegistry registers all Job beans by itself
  @Bean
  public JobRegistry jobRegistry() {
    return new MapJobRegistry();
  }
}
```

The `application.yml` file:

* `spring.application.name` is also the name of the task. Spring Boot adds it to every log line.
* `spring.cloud.task.batch.fail-on-job-failure` makes a failed job fail the task.

```yaml
spring:
  application:
    # also the name of the task
    name: capitalize-names-task
  cloud:
    task:
      batch:
        # end the task with a non-zero exit code when the job fails
        fail-on-job-failure: true
```

## Testing the Task

`SpringBatchApplicationTests` starts the application with `@SpringBootTest`, which runs the job inside the task, as `java -jar` would:

* `recordsTheRunAsATask()` reads the latest task execution with the [`TaskExplorer`](https://docs.spring.io/spring-cloud-task/reference/features.html#features-lifecycle), which Spring Cloud Task configures. The task ended with exit code 0, and `getJobExecutionIdsByTaskExecutionId()` finds the one job execution it ran, which the `JobRepository` shows as completed.
* `endsTheTaskWithAnErrorWhenTheJobFails()` starts the application a second time, with a missing input file, as the `main()` method would. `SpringApplication.run()` throws the `TaskException` of the failed job, and the [`OutputCaptureExtension`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/test/system/OutputCaptureExtension.html) shows that the task ended with exit code 1. This run uses its own in-memory database: Spring Boot gives every embedded database a unique name.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.cloud.task.listener.TaskException;
import org.springframework.cloud.task.repository.TaskExecution;
import org.springframework.cloud.task.repository.TaskExplorer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private TaskExplorer taskExplorer;

  @Autowired
  private JobRepository jobRepository;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputDir.resolve("persons.txt").toUri().toString());
  }

  @Test
  void recordsTheRunAsATask() {
    // the application ran the job when it started, inside the task
    TaskExecution taskExecution =
        taskExplorer.getLatestTaskExecutionForTaskName("capitalize-names-task");
    assertThat(taskExecution.getExitCode()).isZero();
    assertThat(taskExecution.getEndTime()).isAfterOrEqualTo(taskExecution.getStartTime());

    Set<Long> jobExecutionIds =
        taskExplorer.getJobExecutionIdsByTaskExecutionId(taskExecution.getExecutionId());
    assertThat(jobExecutionIds).singleElement()
        .extracting(id -> jobRepository.getJobExecution(id).getStatus())
        .isEqualTo(BatchStatus.COMPLETED);
  }

  @Test
  void endsTheTaskWithAnErrorWhenTheJobFails(CapturedOutput output) {
    assertThatThrownBy(() -> SpringApplication.run(SpringBatchApplication.class,
        "--app.input-file=classpath:csv/missing.csv",
        "--app.output-file=" + outputDir.resolve("failed.txt").toUri()))
        .isInstanceOf(TaskException.class);

    assertThat(output).contains("task 'capitalize-names-task' ended with exit code 1");
  }
}
```

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

> [!NOTE]
> The second test makes the job fail on purpose, so the test output contains `ERROR` log lines with a stack trace: "Encountered an error executing step capitalizeNamesStep", "The following Jobs have failed" and "Application run failed". The test passes all the same.

## Running the Task

Package the application and run it:

```bash
./mvnw package
java -jar target/spring-batch-task-0.0.1-SNAPSHOT.jar
```

The task starts before the job, and ends after it:

```text
2026-12-16T18:32:26.903+01:00  INFO 5132 --- [capitalize-names-task] [           main] c.c.batch.TaskExecutionLogger            : task 'capitalize-names-task' started, execution id 1
2026-12-16T18:32:26.917+01:00  INFO 5132 --- [capitalize-names-task] [           main] c.codenotfound.SpringBatchApplication    : Started SpringBatchApplication in 1.466 seconds (process running for 1.813)
2026-12-16T18:32:26.980+01:00  INFO 5132 --- [capitalize-names-task] [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{}]
2026-12-16T18:32:27.006+01:00  INFO 5132 --- [capitalize-names-task] [           main] o.s.batch.core.step.AbstractStep         : Executing step: [capitalizeNamesStep]
2026-12-16T18:32:27.018+01:00  INFO 5132 --- [capitalize-names-task] [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=John, lastName=Doe]' into 'Person[firstName=JOHN, lastName=DOE]'
2026-12-16T18:32:27.019+01:00  INFO 5132 --- [capitalize-names-task] [           main] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Jane, lastName=Doe]' into 'Person[firstName=JANE, lastName=DOE]'
2026-12-16T18:32:27.037+01:00  INFO 5132 --- [capitalize-names-task] [           main] o.s.batch.core.step.AbstractStep         : Step: [capitalizeNamesStep] executed in 30ms
2026-12-16T18:32:27.043+01:00  INFO 5132 --- [capitalize-names-task] [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{}] and the following status: [COMPLETED] in 58ms
2026-12-16T18:32:27.046+01:00  INFO 5132 --- [capitalize-names-task] [           main] c.c.batch.TaskExecutionLogger            : task 'capitalize-names-task' ended with exit code 0
```

Run it with an input file that doesn't exist, and the job fails, and the task with it. The application exits with exit code 1:

```bash
java -jar target/spring-batch-task-0.0.1-SNAPSHOT.jar --app.input-file=classpath:csv/missing.csv
```

```text
2026-12-16T18:32:28.882+01:00  INFO 2004 --- [capitalize-names-task] [           main] c.c.batch.TaskExecutionLogger            : task 'capitalize-names-task' started, execution id 1
2026-12-16T18:32:28.895+01:00  INFO 2004 --- [capitalize-names-task] [           main] c.codenotfound.SpringBatchApplication    : Started SpringBatchApplication in 1.44 seconds (process running for 1.784)
2026-12-16T18:32:28.955+01:00  INFO 2004 --- [capitalize-names-task] [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{}]
2026-12-16T18:32:28.979+01:00  INFO 2004 --- [capitalize-names-task] [           main] o.s.batch.core.step.AbstractStep         : Executing step: [capitalizeNamesStep]
2026-12-16T18:32:28.981+01:00 ERROR 2004 --- [capitalize-names-task] [           main] o.s.batch.core.step.AbstractStep         : Encountered an error executing step capitalizeNamesStep in job capitalizeNamesJob
org.springframework.batch.infrastructure.item.ItemStreamException: Failed to initialize the reader
...
Caused by: java.lang.IllegalStateException: Input resource must exist (reader is in 'strict' mode): class path resource [csv/missing.csv]
...
2026-12-16T18:32:28.984+01:00  INFO 2004 --- [capitalize-names-task] [           main] o.s.batch.core.step.AbstractStep         : Step: [capitalizeNamesStep] executed in 6ms
2026-12-16T18:32:28.990+01:00  INFO 2004 --- [capitalize-names-task] [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{}] and the following status: [FAILED] in 30ms
2026-12-16T18:32:28.991+01:00 ERROR 2004 --- [capitalize-names-task] [           main] c.t.b.h.TaskJobLauncherApplicationRunner : The following Jobs have failed: 
Job capitalizeNamesJob failed during execution for job instance id 1 with jobExecutionId of 1 
2026-12-16T18:32:28.992+01:00  INFO 2004 --- [capitalize-names-task] [           main] c.c.batch.TaskExecutionLogger            : task 'capitalize-names-task' ended with exit code 1
2026-12-16T18:32:29.020+01:00 ERROR 2004 --- [capitalize-names-task] [           main] o.s.boot.SpringApplication               : Application run failed
org.springframework.cloud.task.listener.TaskException: The following Jobs have failed: 
Job capitalizeNamesJob failed during execution for job instance id 1 with jobExecutionId of 1 
...
```

> [!TIP]
> To keep the task executions after the application stops, and to share them with other tools, point `spring.datasource.url` to a database server. Spring Cloud Task creates its tables there as well (`spring.cloud.task.initialize-enabled`, `true` by default), but Spring Boot only creates the Spring Batch tables in an embedded database: create those with the scripts in `spring-batch-core`, as the [Spring Batch Embedded Database Example](../spring-batch-embedded-database/README.md) explains.

## Summary

You turned a Spring Batch application into a Spring Cloud Task that records every run, linked the task to the job executions it ran, logged the task with a listener, and made a failed job fail the task.

This is the last tutorial of the learning path. Head back to the [Spring Batch tutorials page](../README.md) for the overview.

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

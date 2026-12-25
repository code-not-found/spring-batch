# Spring Batch Embedded Database Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-embedded-database/)._

This guide walks you through the process of storing the metadata of [Spring Batch](https://spring.io/projects/spring-batch) jobs in an embedded H2 database, with [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot application with a batch job that converts the names of persons to upper case, and that records every run in an embedded [H2](https://h2database.com/) database. The tests read the metadata of a run from the database, and show that a job instance that completed can't run again.

## What You Need

* About 7 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the H2 database runs inside the application.

This tutorial builds on the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md). The job is the same, only the `pom.xml` and the tests change.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## Why a Database?

The jobs in the previous tutorials used a `ResourcelessJobRepository`, which keeps no history: Spring Batch doesn't know which jobs ran before. A job repository in a database stores every run in [a set of tables](https://docs.spring.io/spring-batch/reference/schema-appendix.html):

| Table | Contains |
| --- | --- |
| `BATCH_JOB_INSTANCE` | a row per job instance: a job together with its identifying job parameters |
| `BATCH_JOB_EXECUTION_PARAMS` | the parameters of every job execution |
| `BATCH_JOB_EXECUTION` | a row per attempt to run a job instance, with its start and end time and its status |
| `BATCH_STEP_EXECUTION` | a row per step execution, with its status and how many items it read, wrote, skipped and committed |
| `BATCH_JOB_EXECUTION_CONTEXT`, `BATCH_STEP_EXECUTION_CONTEXT` | the state that the job and the steps save, such as the position of a reader in its file |

With that history, Spring Batch can do two things it couldn't do before:

* A job instance that completed is not run again. A job instance is identified by the job name and its **identifying** job parameters, so the same job runs once for every set of parameters, for example once for every day.
* A job instance that failed can be restarted, with the same parameters. The restarted step continues where it stopped, thanks to the state saved in the execution context.

```mermaid
flowchart TD
    A[JobOperator] -->|capitalizeNamesJob + parameters| B{completed instance with these parameters?}
    B -->|yes| C[JobInstanceAlreadyCompleteException]
    B -->|no| D[new job execution]
    D --> E[capitalizeNamesStep]
    D -.->|BATCH_JOB_*| F[(H2 database)]
    E -.->|BATCH_STEP_*| F
```

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* H2 Database 2.5 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-embedded-database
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

## Maven Setup

In [Spring Initializr](https://start.spring.io/), select **Spring Batch JDBC** and **H2 Database**:

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.0&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-batch-embedded-database&name=spring-batch-embedded-database&description=Spring%20Batch%20Embedded%20Database%20Example&packageName=com.codenotfound&dependencies=batch-jdbc,h2)**

* `spring-boot-starter-batch-jdbc` brings in Spring Batch with the Spring Boot auto-configuration of a JDBC job repository, and Spring Boot's JDBC support (a `DataSource` with the HikariCP connection pool).
* `h2` is the H2 database engine. It is only needed at runtime: our code doesn't use H2 classes.
* `spring-boot-starter-batch-jdbc-test` adds the Spring Batch and JDBC test support to `spring-boot-starter-test`.

Spring Initializr also adds `spring-boot-h2console`, the H2 web console. We leave it out: it only works in a web application, and our application stops when the job is done.

> [!WARNING]
> Choose **Spring Batch JDBC**, not **Spring Batch**. Spring Initializr turns **Spring Batch** with **H2 Database** into `spring-boot-starter-batch`, which has no JDBC job repository: the application then runs with the `ResourcelessJobRepository`, and the H2 database stays unused.

```xml
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch-jdbc</artifactId>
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
```

## Configuring the Database

There is nothing to configure: the job, the `application.yml` and the rest of the code are the same as in the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md). Spring Boot sees the new dependencies and changes the infrastructure under the job:

| Bean | Used by | Configured by |
| --- | --- | --- |
| `DataSource` | the job repository | `spring.datasource.*`. Without a URL, Spring Boot starts an embedded in-memory database: H2, because it is on the classpath. |
| `JobRepository` | the job and the step | `spring.batch.jdbc.*`. It is a JDBC job repository now, on the `DataSource`. |
| `PlatformTransactionManager` | the job repository and the chunk-oriented step | Spring Boot creates a `JdbcTransactionManager` for the `DataSource` |

`spring.batch.jdbc.initialize-schema` decides whether Spring Boot creates the Spring Batch tables when the application starts. Its default, `embedded`, creates them in an embedded database only: in a database server, you create them yourself, with the scripts that Spring Batch ships in `spring-batch-core` (`org/springframework/batch/core/schema-*.sql`).

> [!NOTE]
> The in-memory database disappears when the application stops, and the metadata with it. To keep it, point `spring.datasource.url` to a database server. An H2 database in a file (`jdbc:h2:file:./target/batch-db`) works too, with `spring.batch.jdbc.initialize-schema: always`. Spring Boot then runs the schema script at every start, and ignores the errors for tables that already exist (`spring.batch.jdbc.continue-on-error` is `true` by default).

## Testing the Job

`SpringBatchApplicationTests` runs the job and reads what Spring Batch stored:

* `storesTheMetadataOfEveryRun()` runs the job and queries the `BATCH_STEP_EXECUTION` table with Spring's `JdbcClient`, which Spring Boot auto-configures. The step read two persons and wrote two persons, in one chunk, so one commit.
* `runsAJobInstanceOnlyOnce()` starts the job twice with the same parameters. The first run completes, the second one is refused with a `JobInstanceAlreadyCompleteException`: the database knows that this job instance completed. With the `ResourcelessJobRepository` of the previous tutorials, the second run would just run the job again.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = "spring.batch.job.enabled=false")
@SpringBatchTest
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private JobOperatorTestUtils jobOperatorTestUtils;

  @Autowired
  private JdbcClient jdbcClient;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputDir.resolve("persons.txt").toUri().toString());
  }

  @Test
  void storesTheMetadataOfEveryRun() throws Exception {
    JobExecution jobExecution = jobOperatorTestUtils.startJob();
    assertThat(jobExecution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

    Map<String, Object> stepExecution = jdbcClient.sql("""
        SELECT STEP_NAME, STATUS, READ_COUNT, WRITE_COUNT, COMMIT_COUNT
        FROM BATCH_STEP_EXECUTION
        WHERE JOB_EXECUTION_ID = ?""")
        .param(jobExecution.getId())
        .query().singleRow();

    assertThat(stepExecution).containsEntry("STEP_NAME", "capitalizeNamesStep")
        .containsEntry("STATUS", "COMPLETED")
        .containsEntry("READ_COUNT", 2L)
        .containsEntry("WRITE_COUNT", 2L)
        .containsEntry("COMMIT_COUNT", 1L);
  }

  @Test
  void runsAJobInstanceOnlyOnce() throws Exception {
    JobParameters jobParameters = jobOperatorTestUtils.getUniqueJobParameters();
    assertThat(jobOperatorTestUtils.startJob(jobParameters).getStatus())
        .isEqualTo(BatchStatus.COMPLETED);

    assertThatThrownBy(() -> jobOperatorTestUtils.startJob(jobParameters))
        .isInstanceOf(JobInstanceAlreadyCompleteException.class);
  }
}
```

> [!TIP]
> You don't need SQL to read the metadata: since Spring Batch 6, the `JobRepository` extends the `JobExplorer` interface, so it has query methods such as `getJobInstances()`, `getJobExecutions()` and `getLastJobExecution()`.

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

## Running the Job

Package the application and run it with a job parameter. Spring Boot passes command line arguments without `--` to the job as [job parameters](https://docs.spring.io/spring-boot/how-to/batch.html#howto.batch.running-from-the-command-line), as identifying `String` parameters by default:

```bash
./mvnw package
java -jar target/spring-batch-embedded-database-0.0.1-SNAPSHOT.jar date=2026-12-16
```

```text
2026-12-16T18:20:50.286+01:00  INFO 6488 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{JobParameter{name='date', value=2026-12-16, type=class java.lang.String, identifying=true}}]
2026-12-16T18:20:50.306+01:00  INFO 6488 --- [           main] o.s.batch.core.step.AbstractStep         : Executing step: [capitalizeNamesStep]
2026-12-16T18:20:50.325+01:00  INFO 6488 --- [           main] o.s.batch.core.step.AbstractStep         : Step: [capitalizeNamesStep] executed in 18ms
2026-12-16T18:20:50.331+01:00  INFO 6488 --- [           main] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{JobParameter{name='date', value=2026-12-16, type=class java.lang.String, identifying=true}}] and the following status: [COMPLETED] in 41ms
```

With a database that keeps its data, such as the H2 file database of the note above, a second run with `date=2026-12-16` fails, and a run with `date=2026-12-17` creates a new job instance:

```text
Caused by: org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException: A job instance already exists and is complete for identifying parameters={JobParameter{name='date', value=2026-12-16, type=class java.lang.String, identifying=true}}.  If you want to run this job again, change the parameters.
```

## Summary

You replaced the in-memory job repository with a JDBC job repository in an embedded H2 database, by changing two dependencies, read the metadata of a run from the Spring Batch tables, and saw that a job instance that completed is not run again.

Next: run the job again and again in a long-running application, on a schedule, in the [Spring Batch Scheduler Example](../spring-batch-scheduler/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

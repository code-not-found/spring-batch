# Spring Batch Scheduler Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-batch-scheduler/)._

This guide walks you through the process of running a [Spring Batch](https://spring.io/projects/spring-batch) job on a schedule with Spring's `@Scheduled` annotation, and of switching the schedule on and off with a REST call, using [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

## What You Will Build

You will build a Spring Boot web application that runs a batch job every 10 seconds, as long as the schedule is switched on. A REST endpoint shows whether the schedule is on, and switches it on or off. The test switches the schedule on through the endpoint and waits for the job to write its output.

## What You Need

* About 9 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and Spring Boot starts an embedded Tomcat.
* To try the endpoint by hand: `curl`, or any other HTTP client.

This tutorial builds on the [Spring Batch Capitalize Names Example](../spring-batch-capitalize-names/README.md). The job is the same, the scheduler and the REST endpoint are new.

> [!TIP]
> If you want to learn more about Spring Batch, head over to the [Spring Batch tutorials page](../README.md).

## How Do You Schedule a Job?

Spring Batch doesn't schedule jobs itself: it runs a job when something asks it to. That something can be:

* A scheduler outside the application, such as `cron` on Linux or the Windows Task Scheduler, which starts the application with `java -jar` at the right time. The application runs the job and stops, as in the previous tutorials.
* A scheduling library inside a running application, such as [Quartz](https://www.quartz-scheduler.org/).
* Spring's own [scheduling support](https://docs.spring.io/spring-framework/reference/integration/scheduling.html#scheduling-annotation-support-scheduled) in a running application: a method annotated with `@Scheduled`, which Spring calls on a schedule.

We use the last option. The application keeps running, and a scheduled method asks the `JobOperator` to start the job every 10 seconds, when the schedule is switched on:

```mermaid
flowchart TD
    A[curl] -->|POST /schedule/enable| B[ScheduleController]
    B -->|setEnabled| C[CapitalizeNamesJobScheduler]
    D[Spring scheduler] -->|every 10 seconds| C
    C -->|when enabled: start with a new time parameter| E[JobOperator]
    E --> F[capitalizeNamesJob]
```

## General Project Overview

Tools used:

* Spring Batch 6.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
spring-batch-scheduler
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
    │   │   │   ├── CapitalizeNamesJobScheduler.java
    │   │   │   ├── PersonItemProcessor.java
    │   │   │   └── ScheduleController.java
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

Next to **Spring Batch**, select **Spring Web** in [Spring Initializr](https://start.spring.io/):

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.0&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-batch-scheduler&name=spring-batch-scheduler&description=Spring%20Batch%20Scheduler%20Example&packageName=com.codenotfound&dependencies=batch,web)**

* `spring-boot-starter-webmvc` brings in Spring MVC, an embedded Tomcat and JSON support. It turns the application into a web application, which keeps running until you stop it.
* `spring-boot-starter-webmvc-test` adds the test support for Spring MVC, such as `MockMvcTester`.

Scheduling needs no extra dependency: it is part of the Spring Framework.

```xml
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-batch-test</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>
```

## Enabling Scheduling

`@EnableScheduling` makes Spring look for `@Scheduled` methods, and call them on their schedule. The application no longer stops after a job: it is a web application now, so it doesn't need the exit code handling of the previous tutorials.

```java
package com.codenotfound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SpringBatchApplication {

  public static void main(String[] args) {
    SpringApplication.run(SpringBatchApplication.class, args);
  }
}
```

## Creating the Scheduler

`CapitalizeNamesJobScheduler` is a Spring bean with a `@Scheduled` method, `runJob()`:

* `cron = "${app.schedule.cron}"` takes the schedule from the `application.yml`. A Spring [cron expression](https://docs.spring.io/spring-framework/reference/integration/scheduling.html#scheduling-cron-expression) has six fields: second, minute, hour, day of month, month and day of week. `*/10 * * * * *` means: every 10 seconds.
* When the schedule is switched off, `runJob()` does nothing.
* Otherwise it starts the job with the `JobOperator` that Spring Boot configured. Every run gets the current time as an identifying job parameter. Every run is then a new job instance: with a job repository in a database, a second run with the same parameters would be refused, as the [Spring Batch Embedded Database Example](../spring-batch-embedded-database/README.md) showed.
* The `enabled` flag is an `AtomicBoolean`: the REST endpoint changes it on a Tomcat thread, and the scheduled method reads it on the scheduler thread.

Spring Boot's scheduler has one thread (`spring.task.scheduling.pool.size` is `1` by default), and `start()` returns when the job is done. So two runs never overlap.

```java
package com.codenotfound.batch;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CapitalizeNamesJobScheduler {

  private static final Logger LOGGER = LoggerFactory.getLogger(CapitalizeNamesJobScheduler.class);

  private final JobOperator jobOperator;
  private final Job capitalizeNamesJob;
  private final AtomicBoolean enabled;

  public CapitalizeNamesJobScheduler(JobOperator jobOperator, Job capitalizeNamesJob,
      @Value("${app.schedule.enabled}") boolean enabled) {
    this.jobOperator = jobOperator;
    this.capitalizeNamesJob = capitalizeNamesJob;
    this.enabled = new AtomicBoolean(enabled);
  }

  @Scheduled(cron = "${app.schedule.cron}")
  public void runJob() throws JobInstanceAlreadyCompleteException,
      JobExecutionAlreadyRunningException, InvalidJobParametersException, JobRestartException {
    if (!enabled.get()) {
      return;
    }

    // a new parameter value for every run, so that every run is a new job instance
    JobParameters jobParameters = new JobParametersBuilder()
        .addLocalDateTime("time", LocalDateTime.now())
        .toJobParameters();
    LOGGER.info("starting the job");
    jobOperator.start(capitalizeNamesJob, jobParameters);
  }

  public boolean isEnabled() {
    return enabled.get();
  }

  public void setEnabled(boolean enabled) {
    if (this.enabled.getAndSet(enabled) != enabled) {
      LOGGER.info("schedule {}", enabled ? "enabled" : "disabled");
    }
  }
}
```

## Switching the Schedule On and Off

`ScheduleController` is a REST controller with three endpoints. Each one returns the state of the schedule as a `ScheduleStatus` record, which Spring MVC writes as JSON, for example `{"enabled":true}`.

* `GET /schedule` shows whether the schedule is on.
* `POST /schedule/enable` switches it on.
* `POST /schedule/disable` switches it off.

The endpoints that change something are `POST` requests: a `GET` request is not supposed to change anything on the server.

```java
package com.codenotfound.batch;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/schedule")
public class ScheduleController {

  private final CapitalizeNamesJobScheduler scheduler;

  public ScheduleController(CapitalizeNamesJobScheduler scheduler) {
    this.scheduler = scheduler;
  }

  @GetMapping
  public ScheduleStatus status() {
    return new ScheduleStatus(scheduler.isEnabled());
  }

  @PostMapping("/enable")
  public ScheduleStatus enable() {
    scheduler.setEnabled(true);
    return status();
  }

  @PostMapping("/disable")
  public ScheduleStatus disable() {
    scheduler.setEnabled(false);
    return status();
  }

  public record ScheduleStatus(boolean enabled) {
  }
}
```

## Configuring the Application

The `application.yml` file:

* `spring.batch.job.enabled: false` stops Spring Boot from running the job when the application starts: the scheduler starts it.
* `app.schedule.cron` is the schedule, `app.schedule.enabled` whether the schedule is on when the application starts.
* Every run overwrites the output file.

```yaml
spring:
  batch:
    job:
      # don't run the job when the application starts: the scheduler starts it
      enabled: false

app:
  schedule:
    # when the scheduler runs the job: second, minute, hour, day of month, month, day of week
    cron: "*/10 * * * * *"
    # whether the schedule is on when the application starts
    enabled: false
  # the CSV file with the persons to convert
  input-file: classpath:csv/persons.csv
  # the file the converted persons are written to, created or overwritten by every run
  output-file: file:target/persons.txt
```

## Testing the Scheduler

`SpringBatchApplicationTests` starts the application with `@SpringBootTest`, without a real web server, and calls the endpoints with [`MockMvcTester`](https://docs.spring.io/spring-framework/reference/testing/mockmvc/assertj.html), which `@AutoConfigureMockMvc` configures.

* The test sets `app.schedule.cron` to every second, so it doesn't have to wait 10 seconds.
* Before and after every test, `disableScheduleAndDeleteOutput()` switches the schedule off and deletes the output file, so that every test starts in the same state.
* `runsTheJobOnceTheScheduleIsEnabled()` checks that the schedule is off, switches it on and waits, with [Awaitility](https://www.awaitility.org/) (part of `spring-boot-starter-test`), at most 5 seconds for the job to write the output file. Then it switches the schedule off again.
* `doesNotRunTheJobWhileTheScheduleIsDisabled()` calls `runJob()` directly, as the scheduler would, and checks that it doesn't run the job.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.codenotfound.batch.CapitalizeNamesJobScheduler;

// runs the scheduler every second, to keep the test short
@SpringBootTest(properties = "app.schedule.cron=* * * * * *")
@AutoConfigureMockMvc
class SpringBatchApplicationTests {

  @TempDir
  static Path outputDir;

  @Autowired
  private MockMvcTester mockMvc;

  @Autowired
  private CapitalizeNamesJobScheduler scheduler;

  @DynamicPropertySource
  static void outputFile(DynamicPropertyRegistry registry) {
    registry.add("app.output-file", () -> outputFile().toUri().toString());
  }

  private static Path outputFile() {
    return outputDir.resolve("persons.txt");
  }

  @BeforeEach
  @AfterEach
  void disableScheduleAndDeleteOutput() throws IOException {
    scheduler.setEnabled(false);
    Files.deleteIfExists(outputFile());
  }

  @Test
  void runsTheJobOnceTheScheduleIsEnabled() {
    assertThat(mockMvc.get().uri("/schedule")).hasStatusOk()
        .bodyJson().extractingPath("$.enabled").isEqualTo(false);

    assertThat(mockMvc.post().uri("/schedule/enable")).hasStatusOk()
        .bodyJson().extractingPath("$.enabled").isEqualTo(true);

    await().atMost(Duration.ofSeconds(5))
        .untilAsserted(() -> assertThat(outputFile()).hasContent("JOHN, DOE\nJANE, DOE"));

    assertThat(mockMvc.post().uri("/schedule/disable")).hasStatusOk()
        .bodyJson().extractingPath("$.enabled").isEqualTo(false);
  }

  @Test
  void doesNotRunTheJobWhileTheScheduleIsDisabled() throws Exception {
    scheduler.runJob();

    assertThat(outputFile()).doesNotExist();
  }
}
```

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

## Running the Application

Start the application:

```bash
./mvnw spring-boot:run
```

In a second terminal, check the schedule and switch it on. Switch it off again after a while:

```bash
curl localhost:8080/schedule
curl -X POST localhost:8080/schedule/enable
curl -X POST localhost:8080/schedule/disable
```

```text
{"enabled":false}
{"enabled":true}
{"enabled":false}
```

While the schedule is on, the job runs every 10 seconds, on the `scheduling-1` thread. The REST calls are handled on Tomcat's threads (`nio-8080-exec-*`):

```text
2026-12-16T18:24:16.120+01:00  INFO 18312 --- [nio-8080-exec-2] c.c.batch.CapitalizeNamesJobScheduler    : schedule enabled
2026-12-16T18:24:20.006+01:00  INFO 18312 --- [   scheduling-1] c.c.batch.CapitalizeNamesJobScheduler    : starting the job
2026-12-16T18:24:20.054+01:00  INFO 18312 --- [   scheduling-1] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{JobParameter{name='time', value=2026-12-16T18:24:20.005333300, type=class java.time.LocalDateTime, identifying=true}}]
2026-12-16T18:24:20.059+01:00  INFO 18312 --- [   scheduling-1] o.s.batch.core.step.AbstractStep         : Executing step: [capitalizeNamesStep]
2026-12-16T18:24:20.069+01:00  INFO 18312 --- [   scheduling-1] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=John, lastName=Doe]' into 'Person[firstName=JOHN, lastName=DOE]'
2026-12-16T18:24:20.070+01:00  INFO 18312 --- [   scheduling-1] c.c.batch.PersonItemProcessor            : converting 'Person[firstName=Jane, lastName=Doe]' into 'Person[firstName=JANE, lastName=DOE]'
2026-12-16T18:24:20.073+01:00  INFO 18312 --- [   scheduling-1] o.s.batch.core.step.AbstractStep         : Step: [capitalizeNamesStep] executed in 13ms
2026-12-16T18:24:20.074+01:00  INFO 18312 --- [   scheduling-1] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{JobParameter{name='time', value=2026-12-16T18:24:20.005333300, type=class java.time.LocalDateTime, identifying=true}}] and the following status: [COMPLETED] in 16ms
2026-12-16T18:24:30.001+01:00  INFO 18312 --- [   scheduling-1] c.c.batch.CapitalizeNamesJobScheduler    : starting the job
2026-12-16T18:24:30.003+01:00  INFO 18312 --- [   scheduling-1] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] launched with the following parameters: [{JobParameter{name='time', value=2026-12-16T18:24:30.001835800, type=class java.time.LocalDateTime, identifying=true}}]
...
2026-12-16T18:24:30.006+01:00  INFO 18312 --- [   scheduling-1] o.s.b.c.l.s.TaskExecutorJobLauncher      : Job: [SimpleJob: [name=capitalizeNamesJob]] completed with the following parameters: [{JobParameter{name='time', value=2026-12-16T18:24:30.001835800, type=class java.time.LocalDateTime, identifying=true}}] and the following status: [COMPLETED] in 2ms
2026-12-16T18:24:37.198+01:00  INFO 18312 --- [nio-8080-exec-5] c.c.batch.CapitalizeNamesJobScheduler    : schedule disabled
```

Stop the application with `Ctrl+C`.

> [!NOTE]
> The schedule lives in the memory of the application: after a restart it is back to `app.schedule.enabled`. Also, when the application runs more than once, for example on two servers, every instance runs the job. A scheduler for a cluster, such as Quartz with a database, or a lock such as [ShedLock](https://github.com/lukas-krecan/ShedLock), makes sure that only one of them does.

## Summary

You ran a Spring Batch job on a cron schedule with Spring's `@Scheduled`, gave every run a unique job parameter, switched the schedule on and off with a REST endpoint, and tested it with `MockMvcTester` and Awaitility.

Next: run the job as a Spring Cloud Task, which records every run of the application, in the [Spring Batch Task Example](../spring-batch-task/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-batch/issues).

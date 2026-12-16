# Spring Batch Tutorials

[![Build](https://github.com/code-not-found/spring-batch/actions/workflows/build.yml/badge.svg)](https://github.com/code-not-found/spring-batch/actions/workflows/build.yml)
[![CodeQL](https://github.com/code-not-found/spring-batch/actions/workflows/codeql.yml/badge.svg)](https://github.com/code-not-found/spring-batch/actions/workflows/codeql.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-batch&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-batch)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-batch&metric=coverage)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-batch)
[![MIT licensed](https://img.shields.io/badge/license-MIT-blue.svg)](./LICENSE)

Hands-on tutorials that get you up and running with [Spring Batch](https://spring.io/projects/spring-batch) in record time.

Every tutorial is a **self-contained Maven project** with detailed explanations, working source code and tests that prove it works. The explanation lives in the `README.md` of each folder, right next to the code it describes. Everything is built and tested on every change with **Spring Boot 4.2**, **Spring Batch 6.1** and **Java 25**.

## What is Spring Batch?

Spring Batch is a framework for **batch processing**: jobs that read a large number of records, process them and write the result, without user interaction. It reads items from a source, processes them and writes them to a destination in chunks, and it keeps track of every run, so that a failed job can be restarted where it stopped. With Spring Boot, a job only needs a few beans: the infrastructure is auto-configured.

## Tutorials

The tutorials are ordered as a learning path. If you are new to Spring Batch, start at the top.

_Would you like to see another tutorial? [Open an issue](https://github.com/code-not-found/spring-batch/issues)._

### Basics

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring Batch Hello World Example](spring-batch-hello-world/README.md) | Create a job with a step that reads a CSV file, turns every line into a greeting and writes the greetings to a file | Up to date |
| [Spring Batch Capitalize Names Example](spring-batch-capitalize-names/README.md) | Read person records from a CSV file, convert them with an item processor and write them as delimited lines | Up to date |

### Reading and Writing Files

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring Batch ItemReader Example](spring-batch-itemreader/README.md) | Build a `FlatFileItemReader` from its parts: line tokenizer, field set mapper and header lines to skip | Up to date |
| [Spring Batch ItemWriter Example](spring-batch-itemwriter/README.md) | Build a `FlatFileItemWriter` from its parts: field extractor and line aggregator | Up to date |
| [Spring Batch Tasklet Example](spring-batch-tasklet/README.md) | Read several input files in one step, then delete them in a second step with a tasklet | Up to date |

### Running Jobs

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring Batch Embedded Database Example](spring-batch-embedded-database/README.md) | Store the job metadata (job instances, executions, step executions) in an embedded H2 database | Up to date |
| [Spring Batch Scheduler Example](spring-batch-scheduler/README.md) | Run a job on a schedule and switch the schedule on and off with a REST call | Up to date |
| [Spring Batch Task Example](spring-batch-task/README.md) | Run a job as a short-lived Spring Cloud Task that records every run in a database | Up to date |

## Requirements

* A JDK. The tutorials use **Java 25**, a free open source build is available from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25). Spring Boot 4 runs on Java 17 and higher, so an older JDK works if you change the `java.version` property in the `pom.xml`.
* Nothing else: every project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/), so you build it with `./mvnw verify` (`mvnw verify` on Windows). Run `./mvnw verify` in the repository root to build all tutorials at once.
* The tutorials that need a database use an embedded H2 database, so you do not need to install a database server.

## Looking for the old versions?

These tutorials used to target Spring Boot 2.1 and Java 11. That code is still available under the [`legacy` tag](https://github.com/code-not-found/spring-batch/tree/legacy). The Spring Cloud Data Flow server of the old `spring-batch-admin` example was left out of this version: the open source [Spring Cloud Data Flow](https://github.com/spring-attic/spring-cloud-dataflow) project is archived, and its last release, 2.11.5 (September 2024), runs on Spring Boot 2.7. The batch application of that example lives on as the [Spring Batch Task Example](spring-batch-task/README.md).

## References

* [Spring Batch - Project](https://spring.io/projects/spring-batch)
* [Spring Batch - Reference Documentation](https://docs.spring.io/spring-batch/reference/)
* [Spring Boot - Spring Batch](https://docs.spring.io/spring-boot/how-to/batch.html)
* [GitHub - spring-projects/spring-batch](https://github.com/spring-projects/spring-batch)
* [Stack Overflow - Spring Batch Questions](https://stackoverflow.com/questions/tagged/spring-batch)

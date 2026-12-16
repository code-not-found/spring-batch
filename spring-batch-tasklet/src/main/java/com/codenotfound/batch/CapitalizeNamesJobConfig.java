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

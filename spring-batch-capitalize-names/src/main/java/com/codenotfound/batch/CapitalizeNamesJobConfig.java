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

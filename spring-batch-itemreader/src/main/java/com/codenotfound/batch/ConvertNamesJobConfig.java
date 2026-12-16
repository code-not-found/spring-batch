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

  @Bean
  public PersonNameProcessor processor() {
    return new PersonNameProcessor();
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

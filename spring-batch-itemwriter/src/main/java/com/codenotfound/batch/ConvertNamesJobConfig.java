package com.codenotfound.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.transform.DelimitedLineAggregator;
import org.springframework.batch.infrastructure.item.file.transform.RecordFieldExtractor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;

import com.codenotfound.model.Person;

@Configuration
public class ConvertNamesJobConfig {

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
    return new FlatFileItemReaderBuilder<Person>()
        .name("personItemReader")
        .resource(inputFile)
        .linesToSkip(1)
        .delimited()
        .names("firstName", "lastName")
        .fieldSetMapper(new PersonFieldSetMapper())
        .build();
  }

  @Bean
  public PersonNameProcessor processor() {
    return new PersonNameProcessor();
  }

  @Bean
  public FlatFileItemWriter<Person> writer(@Value("${app.output-file}") WritableResource outputFile) {
    // extracts the values to write from a Person: all record components, in declaration order
    RecordFieldExtractor<Person> fieldExtractor = new RecordFieldExtractor<>(Person.class);

    // joins the extracted values into one line
    DelimitedLineAggregator<Person> lineAggregator = new DelimitedLineAggregator<>();
    lineAggregator.setDelimiter(";");
    lineAggregator.setFieldExtractor(fieldExtractor);

    FlatFileItemWriter<Person> writer = new FlatFileItemWriter<>(outputFile, lineAggregator);
    writer.setName("personItemWriter");
    // the first line of the file names the columns
    writer.setHeaderCallback(headerWriter -> headerWriter.write("FIRST_NAME;LAST_NAME"));

    return writer;
  }
}

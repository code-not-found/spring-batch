package com.codenotfound.batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.core.io.ClassPathResource;

import com.codenotfound.model.Person;

class PersonItemReaderTests {

  @Test
  void readsAllPersonsWithoutTheHeader() throws Exception {
    FlatFileItemReader<Person> reader =
        new ConvertNamesJobConfig().reader(new ClassPathResource("csv/persons.csv"));

    List<Person> persons = new ArrayList<>();
    reader.open(new ExecutionContext());
    try {
      Person person;
      while ((person = reader.read()) != null) {
        persons.add(person);
      }
    } finally {
      reader.close();
    }

    assertThat(persons).hasSize(10)
        .startsWith(new Person("Jack", "Doe"))
        .endsWith(new Person("Julia", "Doe"));
  }
}

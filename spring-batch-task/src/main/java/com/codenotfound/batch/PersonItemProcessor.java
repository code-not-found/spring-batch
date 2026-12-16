package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import com.codenotfound.model.Person;

public class PersonItemProcessor implements ItemProcessor<Person, Person> {

  private static final Logger LOGGER = LoggerFactory.getLogger(PersonItemProcessor.class);

  @Override
  public Person process(Person person) {
    Person result = new Person(person.firstName().toUpperCase(), person.lastName().toUpperCase());

    LOGGER.info("converting '{}' into '{}'", person, result);
    return result;
  }
}

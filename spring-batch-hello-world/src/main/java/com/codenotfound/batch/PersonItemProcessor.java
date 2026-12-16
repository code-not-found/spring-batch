package com.codenotfound.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import com.codenotfound.model.Person;

public class PersonItemProcessor implements ItemProcessor<Person, String> {

  private static final Logger LOGGER = LoggerFactory.getLogger(PersonItemProcessor.class);

  @Override
  public String process(Person person) {
    String greeting = "Hello " + person.firstName() + " " + person.lastName() + "!";

    LOGGER.info("converting '{}' into '{}'", person, greeting);
    return greeting;
  }
}

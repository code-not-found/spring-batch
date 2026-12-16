package com.codenotfound.batch;

import org.springframework.batch.infrastructure.item.file.mapping.FieldSetMapper;
import org.springframework.batch.infrastructure.item.file.transform.FieldSet;

import com.codenotfound.model.Person;

public class PersonFieldSetMapper implements FieldSetMapper<Person> {

  @Override
  public Person mapFieldSet(FieldSet fieldSet) {
    // readString() removes the spaces around a value, readRawString() keeps them
    return new Person(fieldSet.readString("firstName"), fieldSet.readString("lastName"));
  }
}

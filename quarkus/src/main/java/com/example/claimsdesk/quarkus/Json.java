package com.example.claimsdesk.quarkus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.hibernate7.Hibernate7Module;
import com.fasterxml.jackson.datatype.hibernate7.Hibernate7Module.Feature;
import io.quarkus.jackson.ObjectMapperCustomizer;
import jakarta.inject.Singleton;

/**
 * The JSON the Spring Boot app writes: Hibernate's lazy-loading rule (a lazy collection not loaded is {@code null}, a
 * lazy to-one not loaded is its id), indented.
 */
@Singleton
class Json implements ObjectMapperCustomizer {

    @Override
    public void customize(ObjectMapper mapper) {
        mapper.registerModule(new Hibernate7Module().configure(Feature.SERIALIZE_IDENTIFIER_FOR_LAZY_NOT_LOADED_OBJECTS, true));
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
    }
}

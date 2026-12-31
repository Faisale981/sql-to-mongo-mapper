package com.acme.mapper;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the SQL-to-MongoDB data mapper service.
 *
 * <p>The service introspects a legacy SQL schema, asks an LLM to design denormalized MongoDB
 * collections, validates and stores the proposed {@linkplain com.acme.mapper.plan.MappingPlan plan},
 * and after human approval creates the collections, migrates the data and verifies the result.
 *
 * <p>Run the JVM with {@code -Duser.timezone=UTC} so that zero-offset SQL timestamps are converted
 * predictably.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MapperApplication {

    /**
     * Starts the application.
     *
     * @param args command line arguments passed to Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(MapperApplication.class, args);
    }
}

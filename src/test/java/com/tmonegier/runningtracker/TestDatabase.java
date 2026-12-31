package com.tmonegier.runningtracker;

import java.io.IOException;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/** A real Postgres, started for the tests. It needs no Docker. */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabase {

	@Bean
	EmbeddedPostgres postgres() throws IOException {
		return EmbeddedPostgres.start();
	}

	@Bean
	DynamicPropertyRegistrar databaseProperties(EmbeddedPostgres postgres) {
		return registry -> registry.add("spring.datasource.url", () -> postgres.getJdbcUrl("postgres", "postgres"));
	}

}

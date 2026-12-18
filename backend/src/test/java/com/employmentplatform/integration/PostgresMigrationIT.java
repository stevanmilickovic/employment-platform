package com.employmentplatform.integration;

import com.employmentplatform.integration.configuration.PostgresIntegrationTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

@SpringJUnitConfig(PostgresIntegrationTestConfiguration.class)
class PostgresMigrationIT {

    @Autowired
    private JdbcClient jdbc;

    @Test
    void givenFreshPostgres_whenLiquibaseRuns_thenSchemaAndSeedDataAreAvailable() {
        assertThat(jdbc.sql("SELECT to_regclass('public.referral')::text").query(String.class).single())
                .isEqualTo("referral");
        assertThat(jdbc.sql("SELECT name FROM catalog_entry WHERE kind = 'JOB_POSITION'").query(String.class).list())
                .contains("Konobar", "Šanker");
    }
}

package com.employmentplatform.catalog;

import java.util.UUID;
import javax.sql.DataSource;

import com.employmentplatform.integration.configuration.PostgresContainerConfiguration;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

@SpringJUnitConfig(PostgresContainerConfiguration.class)
class CatalogUpgradeIT {

    @Autowired
    private DataSource dataSource;

    @Test
    void givenPreCatalogRecords_whenUpgrading_thenPreservesIdsAndOnlyBackfillsExactMatches() throws Exception {
        migrate("classpath:db/changelog/pre-catalog.yaml");
        JdbcClient jdbc = JdbcClient.create(dataSource);
        UUID employer = UUID.randomUUID();
        UUID position = UUID.randomUUID();
        UUID listing = UUID.randomUUID();
        jdbc.sql("INSERT INTO employer (id, name, workplace_type, city, country) VALUES (?, 'Hotel', 'hotel', 'Budva', 'Crna Gora')")
                .param(employer).update();
        jdbc.sql("INSERT INTO job_position (id, name) VALUES (?, 'Kuvar')").param(position).update();
        jdbc.sql("""
                INSERT INTO job_listing (id, employer_id, position_id, status, title, description, city, country,
                    headcount, filled, show_employer_name, created_at)
                VALUES (?, ?, ?, 'DRAFT', 'Old opening', 'Original', 'Unknown', 'Crna Gora', 1, false, false, now())
                """).params(listing, employer, position).update();

        migrate("classpath:db/changelog/db.changelog-master.yaml");

        assertThat(jdbc.sql("SELECT id FROM catalog_entry WHERE name = 'Kuvar'").query(UUID.class).single()).isEqualTo(position);
        assertThat(jdbc.sql("SELECT name FROM catalog_entry WHERE id = (SELECT location_id FROM employer WHERE id = ?)")
                .param(employer).query(String.class).single()).isEqualTo("Budva");
        assertThat(jdbc.sql("SELECT name FROM catalog_entry WHERE id = (SELECT workplace_type_id FROM employer WHERE id = ?)")
                .param(employer).query(String.class).single()).isEqualTo("Hotel");
        var preserved = jdbc.sql("SELECT position_id, city, location_id FROM job_listing WHERE id = ?").param(listing).query().singleRow();
        assertThat(preserved.get("position_id")).isEqualTo(position);
        assertThat(preserved.get("city")).isEqualTo("Unknown");
        assertThat(preserved.get("location_id")).isNull();
    }

    private void migrate(String changelog) throws Exception {
        SpringLiquibase liquibase = new SpringLiquibase();
        liquibase.setDataSource(dataSource);
        liquibase.setChangeLog(changelog);
        liquibase.afterPropertiesSet();
    }
}

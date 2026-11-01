package com.restaurant.management.database;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class DatabaseMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Flyway schema history and core baseline tables should exist")
    void baselineCoreTablesAndFlywayHistoryShouldExist() {
        // Verify flyway schema history table exists and has baseline V1 executed
        Integer flywayCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '1' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayCount).isNotNull().isGreaterThan(0);

        // Core tables defined in current domain model
        List<String> coreTables = List.of(
                "users",
                "categories",
                "menu_items",
                "restaurant_tables",
                "reservations",
                "orders",
                "order_items"
        );

        for (String table : coreTables) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + table,
                    Integer.class
            );
            assertThat(count).as("Table " + table + " should exist and be queryable").isNotNull();
        }
    }
}


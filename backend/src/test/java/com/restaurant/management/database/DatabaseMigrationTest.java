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
        // Verify flyway schema history table exists and has baseline V1, V2, V3, V4, V5 executed
        Integer flywayV1Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '1' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV1Count).isNotNull().isGreaterThan(0);

        Integer flywayV2Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '2' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV2Count).isNotNull().isGreaterThan(0);

        Integer flywayV3Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '3' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV3Count).isNotNull().isGreaterThan(0);

        Integer flywayV4Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '4' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV4Count).isNotNull().isGreaterThan(0);

        Integer flywayV5Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '5' AND \"success\" = TRUE",
                Integer.class
        );
        assertThat(flywayV5Count).isNotNull().isGreaterThan(0);

        // Core tables defined in current domain model + dining sessions + payments & history + kitchen
        List<String> coreTables = List.of(
                "users",
                "categories",
                "menu_items",
                "restaurant_tables",
                "reservations",
                "orders",
                "order_items",
                "dining_sessions",
                "table_assignments",
                "payments",
                "payment_transactions",
                "order_status_history",
                "order_item_status_history",
                "kitchen_tickets",
                "kitchen_ticket_items"
        );

        for (String table : coreTables) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + table,
                    Integer.class
            );
            assertThat(count).as("Table " + table + " should exist and be queryable").isNotNull();
        }

        // Verify V2 snapshot columns on order_items
        Integer snapshotColumnCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(item_name_snapshot) FROM order_items",
                Integer.class
        );
        assertThat(snapshotColumnCount).isNotNull();

        // Verify V3 column on orders
        Integer sessionColumnCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(dining_session_id) FROM orders",
                Integer.class
        );
        assertThat(sessionColumnCount).isNotNull();
    }
}

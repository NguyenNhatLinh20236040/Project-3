package com.restaurant.management.database;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class SchemaIntegrityTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Verify all Flyway migrations V1 to V5 executed successfully")
    void allFlywayMigrationsExecutedSuccessfully() {
        for (int v = 1; v <= 5; v++) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '" + v + "' AND \"success\" = TRUE",
                    Integer.class
            );
            assertThat(count)
                    .as("Flyway version V" + v + " should be successfully recorded")
                    .isNotNull()
                    .isGreaterThan(0);
        }
    }

    @Test
    @DisplayName("Verify all 15 relational tables exist and are queryable")
    void allRelationalTablesExist() {
        List<String> tables = List.of(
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

        for (String table : tables) {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
            assertThat(count).as("Table " + table + " must exist and be queryable").isNotNull();
        }
    }

    @Test
    @DisplayName("Verify decimal money, snapshots, and backward-compatible columns")
    void verifyCoreColumnIntegrity() {
        // Decimal money columns
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(price) FROM menu_items", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(price) FROM order_items", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(unit_price) FROM order_items", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(total_amount) FROM orders", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(final_amount) FROM orders", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(amount) FROM payments", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(amount) FROM payment_transactions", Integer.class)).isNotNull();

        // Snapshot column
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(item_name_snapshot) FROM order_items", Integer.class)).isNotNull();

        // Dual relation for backward compatibility
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(table_id) FROM orders", Integer.class)).isNotNull();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(dining_session_id) FROM orders", Integer.class)).isNotNull();
    }
}


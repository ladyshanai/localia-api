package com.localia.api.menu;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MenuMigrationTest {

    private static final String URL = "jdbc:h2:mem:menu-migration;DB_CLOSE_DELAY=-1";

    @Test
    void catalogs_areMergedIntoOneMenu() throws Exception {
        Flyway.configure().dataSource(URL, "sa", "").target("2").load().migrate();

        try (var connection = DriverManager.getConnection(URL, "sa", "");
             var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO app_user (id, google_sub, email, name, active, created_at, updated_at)
                    VALUES (1, 'sub', 'a@example.com', 'A', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """);
            statement.execute("""
                    INSERT INTO business (id, owner_id, name, slug, published, active, created_at, updated_at)
                    VALUES (7, 1, 'Local', 'local', TRUE, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """);
            statement.execute("""
                    INSERT INTO catalog (id, business_id, name, currency, whatsapp_enabled, active, display_order, created_at, updated_at)
                    VALUES (1, 7, 'Comidas', 'ARS', FALSE, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
                           (2, 7, 'Bebidas', 'ARS', FALSE, TRUE, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
                           (3, 7, 'Viejo', 'ARS', FALSE, FALSE, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """);
            statement.execute("""
                    INSERT INTO category (id, catalog_id, name, display_order, active, created_at)
                    VALUES (1, 2, 'Gaseosas', 0, TRUE, CURRENT_TIMESTAMP),
                           (2, 1, 'Empanadas', 1, TRUE, CURRENT_TIMESTAMP),
                           (3, 1, 'Pizzas', 0, TRUE, CURRENT_TIMESTAMP),
                           (4, 3, 'Retirada', 0, TRUE, CURRENT_TIMESTAMP)
                    """);
            statement.execute("""
                    INSERT INTO item (category_id, name, price, available, featured, display_order, active, created_at, updated_at)
                    VALUES (3, 'Muzzarella', 100, TRUE, FALSE, 0, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """);

            Flyway.configure().dataSource(URL, "sa", "").load().migrate();

            List<String> result = new ArrayList<>();
            try (var rows = statement.executeQuery("""
                    SELECT c.business_id, c.name, c.active, COUNT(i.id)
                    FROM category c LEFT JOIN item i ON i.category_id = c.id
                    GROUP BY c.id, c.business_id, c.name, c.active, c.display_order
                    ORDER BY c.display_order
                    """)) {
                while (rows.next()) {
                    result.add(rows.getLong(1) + " " + rows.getString(2) + " " + rows.getBoolean(3) + " " + rows.getInt(4));
                }
            }

            assertThat(result).containsExactly(
                    "7 Pizzas true 1",
                    "7 Empanadas true 0",
                    "7 Gaseosas true 0",
                    "7 Retirada false 0"
            );
        }
    }
}

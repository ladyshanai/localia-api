package com.localia.api.team;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.assertThat;

class MemberMigrationTest {

    private static final String URL = "jdbc:h2:mem:member-migration;DB_CLOSE_DELAY=-1";

    @Test
    void existingOwners_becomeMembers() throws Exception {
        Flyway.configure().dataSource(URL, "sa", "").target("1").load().migrate();

        try (var connection = DriverManager.getConnection(URL, "sa", "");
             var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO app_user (google_sub, email, name, active, created_at, updated_at)
                    VALUES ('sub', 'a@example.com', 'A', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """);
            statement.execute("""
                    INSERT INTO business (owner_id, name, slug, published, active, created_at, updated_at)
                    SELECT id, 'Local', 'local', FALSE, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM app_user
                    """);

            Flyway.configure().dataSource(URL, "sa", "").load().migrate();

            try (var rows = statement.executeQuery("""
                    SELECT m.role FROM business_member m
                    JOIN business b ON b.id = m.business_id AND b.owner_id = m.user_id
                    """)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("OWNER");
                assertThat(rows.next()).isFalse();
            }
        }
    }
}

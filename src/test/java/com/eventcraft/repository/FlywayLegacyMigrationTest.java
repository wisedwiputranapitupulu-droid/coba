package com.eventcraft.repository;

import org.flywaydb.core.Flyway;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlywayLegacyMigrationTest {

    @Test
    void baselinesLegacySchemaAndPreservesEventsAndChildren() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:legacy-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        createLegacySchema(jdbc);
        jdbc.update("INSERT INTO app_user (id, full_name, email, password_hash) "
                        + "VALUES (1, 'Pemilik', 'owner@example.com', 'hash')");
        jdbc.update("INSERT INTO event (id, name, type, event_date, start_time, end_time, participants, status, user_id) "
                        + "VALUES (1, 'Acara Lama', 'Seminar', ?, ?, ?, 20, 'DRAFT', 1)",
                LocalDate.of(2026, 12, 10), LocalTime.of(8, 0), LocalTime.of(9, 0));
        jdbc.update("INSERT INTO rundown_item (id, event_id, start_time, end_time, title) "
                + "VALUES (1, 1, '08:00', '09:00', 'Sesi lama')");
        jdbc.update("INSERT INTO checklist_item (id, event_id, title, deadline) "
                + "VALUES (1, 1, 'Tugas lama', '2026-12-09')");

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration/h2")
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .load()
                .migrate();

        assertEquals("Acara Lama", jdbc.queryForObject(
                "SELECT name FROM eventcraft_event WHERE id = 1", String.class));
        assertEquals("Sesi lama", jdbc.queryForObject(
                "SELECT title FROM rundown_item WHERE id = 1", String.class));
        assertEquals("Tugas lama", jdbc.queryForObject(
                "SELECT title FROM checklist_item WHERE id = 1", String.class));
    }

    private void createLegacySchema(JdbcTemplate jdbc) {
        jdbc.execute("CREATE TABLE app_user (id BIGINT AUTO_INCREMENT PRIMARY KEY, full_name VARCHAR(100) NOT NULL, "
                + "email VARCHAR(150) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL, "
                + "role VARCHAR(20) NOT NULL DEFAULT 'USER', created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        jdbc.execute("CREATE TABLE event (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(200) NOT NULL, "
                + "type VARCHAR(50) NOT NULL, event_date DATE NOT NULL, start_time TIME NOT NULL, end_time TIME NOT NULL, "
                + "participants INT NOT NULL, notes VARCHAR(2000), status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', "
                + "promo_text CLOB, user_id BIGINT, FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE)");
        jdbc.execute("CREATE TABLE rundown_item (id BIGINT AUTO_INCREMENT PRIMARY KEY, event_id BIGINT NOT NULL, "
                + "start_time VARCHAR(5) NOT NULL, end_time VARCHAR(5) NOT NULL, title VARCHAR(200) NOT NULL, "
                + "description VARCHAR(1000), pic VARCHAR(100), FOREIGN KEY (event_id) REFERENCES event(id) ON DELETE CASCADE)");
        jdbc.execute("CREATE TABLE checklist_item (id BIGINT AUTO_INCREMENT PRIMARY KEY, event_id BIGINT NOT NULL, "
                + "title VARCHAR(300) NOT NULL, category VARCHAR(50), deadline VARCHAR(20), done BOOLEAN NOT NULL DEFAULT FALSE, "
                + "FOREIGN KEY (event_id) REFERENCES event(id) ON DELETE CASCADE)");
    }
}

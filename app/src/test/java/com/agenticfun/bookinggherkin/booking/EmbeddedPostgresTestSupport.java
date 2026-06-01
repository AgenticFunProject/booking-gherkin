package com.agenticfun.bookinggherkin.booking;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

abstract class EmbeddedPostgresTestSupport {

    private static final EmbeddedPostgres POSTGRES = startEmbeddedPostgres();

    @DynamicPropertySource
    static void registerPostgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", EmbeddedPostgresTestSupport::jdbcUrl);
        registry.add("spring.datasource.username", EmbeddedPostgresTestSupport::username);
        registry.add("spring.datasource.password", EmbeddedPostgresTestSupport::password);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.sql.init.mode", () -> "always");
    }

    protected static String jdbcUrl() {
        return POSTGRES.getJdbcUrl("postgres", "postgres");
    }

    protected static String username() {
        return "postgres";
    }

    protected static String password() {
        return "postgres";
    }

    protected static void dropBookingsTable() {
        try (Connection connection = DriverManager.getConnection(jdbcUrl(), username(), password());
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("drop table if exists bookings");
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to reset embedded PostgreSQL bookings table", ex);
        }
    }

    private static EmbeddedPostgres startEmbeddedPostgres() {
        try {
            return EmbeddedPostgres.builder().setPort(0).start();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to start embedded PostgreSQL for tests", ex);
        }
    }
}

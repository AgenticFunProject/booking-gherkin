package com.agenticfun.bookinggherkin.booking;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PostgresBookingPersistenceStore {

    private static final TypeReference<List<EquipmentLine>> EQUIPMENT_LIST = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public PostgresBookingPersistenceStore(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public synchronized List<BookingResponse> load() {
        try {
            return jdbcTemplate.query("""
                            select id,
                                   customer_id,
                                   schedule_id,
                                   quote_id,
                                   customer_name,
                                   customer_email,
                                   customer_phone,
                                   cargo_description,
                                   cargo_weight_kg,
                                   equipment_json,
                                   status,
                                   booking_reference,
                                   created_at_epoch_millis,
                                   updated_at_epoch_millis
                              from bookings
                          order by id
                            """,
                    (rs, rowNum) -> mapRow(rs));
        } catch (DataAccessException ex) {
            if (isMissingTable(ex)) {
                return List.of();
            }
            throw ex;
        }
    }

    public synchronized void save(Collection<BookingResponse> bookings) {
        try {
            jdbcTemplate.update("delete from bookings");
            List<BookingResponse> ordered = bookings.stream()
                    .sorted(Comparator.comparingLong(BookingResponse::id))
                    .toList();
            if (ordered.isEmpty()) {
                return;
            }

            jdbcTemplate.batchUpdate("""
                            insert into bookings (
                                id,
                                customer_id,
                                schedule_id,
                                quote_id,
                                customer_name,
                                customer_email,
                                customer_phone,
                                cargo_description,
                                cargo_weight_kg,
                                equipment_json,
                                status,
                                booking_reference,
                                created_at_epoch_millis,
                                updated_at_epoch_millis
                            ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    new BatchPreparedStatementSetter() {
                        @Override
                        public void setValues(PreparedStatement ps, int i) throws SQLException {
                            BookingResponse booking = ordered.get(i);
                            ps.setLong(1, booking.id());
                            ps.setLong(2, booking.customerId());
                            ps.setLong(3, booking.scheduleId());
                            ps.setLong(4, booking.quoteId());
                            ps.setString(5, booking.customer().name());
                            ps.setString(6, booking.customer().email());
                            ps.setString(7, booking.customer().phone());
                            ps.setString(8, booking.cargo().description());
                            ps.setBigDecimal(9, booking.cargo().weightKg());
                            ps.setString(10, equipmentJson(booking.equipment()));
                            ps.setString(11, booking.status().name());
                            ps.setString(12, booking.bookingReference());
                            ps.setLong(13, booking.createdAt().toEpochMilli());
                            ps.setLong(14, booking.updatedAt().toEpochMilli());
                        }

                        @Override
                        public int getBatchSize() {
                            return ordered.size();
                        }
                    });
        } catch (DataAccessException ex) {
            throw new BookingPersistenceException("Failed to save bookings to PostgreSQL", ex);
        }
    }

    public synchronized void clear() {
        try {
            jdbcTemplate.update("delete from bookings");
        } catch (DataAccessException ex) {
            if (isMissingTable(ex)) {
                return;
            }
            throw new BookingPersistenceException("Failed to clear bookings from PostgreSQL", ex);
        }
    }

    private BookingResponse mapRow(ResultSet rs) throws SQLException {
        try {
            return new BookingResponse(
                    rs.getLong("id"),
                    rs.getLong("customer_id"),
                    rs.getLong("schedule_id"),
                    rs.getLong("quote_id"),
                    new CustomerDetails(
                            rs.getString("customer_name"),
                            rs.getString("customer_email"),
                            rs.getString("customer_phone")),
                    new CargoDetails(
                            rs.getString("cargo_description"),
                            rs.getBigDecimal("cargo_weight_kg")),
                    objectMapper.readValue(rs.getString("equipment_json"), EQUIPMENT_LIST),
                    BookingStatus.valueOf(rs.getString("status")),
                    rs.getString("booking_reference"),
                    java.time.Instant.ofEpochMilli(rs.getLong("created_at_epoch_millis")),
                    java.time.Instant.ofEpochMilli(rs.getLong("updated_at_epoch_millis")));
        } catch (JsonProcessingException ex) {
            throw new BookingPersistenceException("Failed to parse booking equipment JSON from PostgreSQL", ex);
        }
    }

    private String equipmentJson(List<EquipmentLine> equipment) {
        try {
            return objectMapper.writeValueAsString(equipment);
        } catch (JsonProcessingException ex) {
            throw new BookingPersistenceException("Failed to serialize booking equipment for PostgreSQL", ex);
        }
    }

    private static boolean isMissingTable(DataAccessException ex) {
        String message = ex.getMostSpecificCause() == null ? ex.getMessage() : ex.getMostSpecificCause().getMessage();
        return message != null && message.contains("bookings");
    }
}

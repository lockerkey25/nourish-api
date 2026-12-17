package com.nourish.weight;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and writes daily weights. */
@Repository
public class WeightRepository {

    private final JdbcClient jdbc;

    public WeightRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The weight logged on that day, if any. */
    public Optional<Double> find(int residentId, LocalDate date) {
        return jdbc.sql("SELECT weight_kg FROM weight_logs WHERE resident_id = ? AND log_date = ?")
                .param(residentId).param(date).query(Double.class).optional();
    }

    /**
     * Saves the weight for that day. If the resident already has one that day it is replaced.
     * "ON CONFLICT ... DO UPDATE" is an upsert: insert, or update if the row already exists.
     * EXCLUDED is the row we tried to insert.
     */
    public void save(int residentId, LocalDate date, double weightKg) {
        jdbc.sql("""
                        INSERT INTO weight_logs (resident_id, log_date, weight_kg) VALUES (?, ?, ?)
                        ON CONFLICT (resident_id, log_date)
                        DO UPDATE SET weight_kg = EXCLUDED.weight_kg, logged_at = now()
                        """)
                .param(residentId).param(date).param(weightKg).update();
    }
}

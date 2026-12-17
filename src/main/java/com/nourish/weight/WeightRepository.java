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
}

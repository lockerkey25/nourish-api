package com.nourish.supplement;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads supplements and what each resident took. */
@Repository
public class SupplementRepository {

    private final JdbcClient jdbc;

    public SupplementRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Supplement> findAll() {
        return jdbc.sql("SELECT * FROM supplements ORDER BY name COLLATE \"C\"")
                .query((rs, row) -> new Supplement(rs.getInt("id"), rs.getString("name"), rs.getString("nutrient"),
                        rs.getString("unit"), rs.getDouble("amount_per_tablet")))
                .list();
    }

    /** Every supplement, with the tablets this resident took on that day. LEFT JOIN keeps supplements with no log. */
    public List<SupplementLog> logsFor(int residentId, LocalDate date) {
        return jdbc.sql("""
                        SELECT s.id, s.name, s.nutrient, s.unit, s.amount_per_tablet, COALESCE(sl.tablets, 0) AS tablets
                        FROM supplements s
                        LEFT JOIN supplement_logs sl
                            ON sl.supplement_id = s.id AND sl.resident_id = ? AND sl.log_date = ?
                        ORDER BY s.name COLLATE "C"
                        """)
                .param(residentId).param(date)
                .query((rs, row) -> new SupplementLog(rs.getInt("id"), rs.getString("name"), rs.getString("nutrient"),
                        rs.getString("unit"), rs.getDouble("amount_per_tablet"), rs.getInt("tablets")))
                .list();
    }
}

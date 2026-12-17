package com.nourish.resident;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads residents from the database.
 *
 * A REPOSITORY is the one place that talks to the database. Controllers and services ask it
 * for objects and never write SQL themselves.
 *
 * JdbcClient is Spring's small helper for plain SQL. Each "?" is filled in with a value,
 * which stops SQL injection (a value can never be read as SQL).
 */
@Repository
public class ResidentRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    // Spring passes in the two things this class needs (dependency injection).
    public ResidentRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Optional<Resident> find(int id) {
        return jdbc.sql("SELECT * FROM residents WHERE id = ?").param(id).query(this::map).optional();
    }

    /** Every resident, ordered by room, like Python. */
    public List<Resident> findAll() {
        // COLLATE "C" sorts by raw character codes, as SQLite did. Postgres would otherwise
        // sort by the database's language rules.
        return jdbc.sql("SELECT * FROM residents ORDER BY room COLLATE \"C\"").query(this::map).list();
    }

    // Turns one row of the table into a Resident. The list columns are JSONB, read as text and parsed.
    private Resident map(ResultSet rs, int rowNumber) throws SQLException {
        return new Resident(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("room"),
                rs.getString("texture"),
                strings(rs.getString("diet_flags")),
                strings(rs.getString("allergies")),
                strings(rs.getString("preferences")),
                rs.getString("sex"),
                rs.getObject("dob", java.time.LocalDate.class),
                rs.getDouble("height_cm"),
                strings(rs.getString("conditions")),
                json.readValue(rs.getString("medications"), new TypeReference<List<Resident.Medication>>() {}));
    }

    private List<String> strings(String jsonText) {
        return json.readValue(jsonText, new TypeReference<List<String>>() {});
    }
}

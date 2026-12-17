package com.nourish.ai;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Saves and reads the AI's raw answers (the meal_analyses table), kept for audit. */
@Repository
public class AnalysisRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public AnalysisRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Saves an answer and returns its new id. "RETURNING id" asks Postgres for the id it just made. */
    public int save(int mealId, String model, String source, TrayAnalysis analysis) {
        return jdbc.sql("INSERT INTO meal_analyses (meal_id, model, source, raw_json) VALUES (?, ?, ?, ?) RETURNING id")
                .param(mealId).param(model).param(source).param(json.writeValueAsString(analysis))
                .query(Integer.class).single();
    }

    /** True if an analysis with this id exists for this meal. */
    public boolean existsForMeal(int analysisId, int mealId) {
        return jdbc.sql("SELECT COUNT(*) FROM meal_analyses WHERE id = ? AND meal_id = ?")
                .param(analysisId).param(mealId).query(Integer.class).single() > 0;
    }

    /**
     * The saved answer, or empty if it cannot be read. An answer saved by an older version of the
     * app may not fit the current shape; Python treated that as "no AI estimates" instead of failing.
     */
    public Optional<TrayAnalysis> find(int analysisId, int mealId) {
        Optional<String> raw = jdbc.sql("SELECT raw_json FROM meal_analyses WHERE id = ? AND meal_id = ?")
                .param(analysisId).param(mealId).query(String.class).optional();
        try {
            return raw.map(text -> json.readValue(text, TrayAnalysis.class));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}

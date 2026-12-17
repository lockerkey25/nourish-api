package com.nourish.dev;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demo helpers that un-log meals, weights and supplements so a demo can be repeated.
 *
 * DANGER: these erase data and have no login. They exist only when the setting
 * nourish.dev-endpoints is true. Never turn it on in a deployment.
 *
 * @ConditionalOnProperty = "only create this class if that setting has this value".
 * When the setting is missing or false, the routes do not exist at all and answer 404.
 */
@RestController
@ConditionalOnProperty(name = "nourish.dev-endpoints", havingValue = "true")
public class DevController {

    public record ResetMeals(List<Integer> resetMeals, LocalDate mealDate) {}

    public record Deleted(int deleted, LocalDate logDate) {}

    private final JdbcClient jdbc;
    private final Clock clock;

    public DevController(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Un-logs meals: deletes their confirmed intake and saved analyses, and sets them back to
     * "served". Filters (all optional): resident_id, meal_type, meal_date (default today).
     */
    @PostMapping("/api/dev/reset-meal")
    @Transactional
    public ResetMeals resetMeal(@RequestParam(name = "resident_id", required = false) Integer residentId,
            @RequestParam(name = "meal_type", required = false) String mealType,
            @RequestParam(name = "meal_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mealDate) {
        LocalDate day = mealDate != null ? mealDate : LocalDate.now(clock);
        // Build "WHERE meal_date = ? AND resident_id = ? ..." from whichever filters were given.
        // Only the fixed column names are added to the text; the values go in as parameters.
        List<Object> params = new ArrayList<>(List.of(day));
        StringBuilder where = new StringBuilder("meal_date = ?");
        if (residentId != null) {
            where.append(" AND resident_id = ?");
            params.add(residentId);
        }
        if (mealType != null) {
            where.append(" AND meal_type = ?");
            params.add(mealType);
        }
        List<Integer> ids = jdbc.sql("SELECT id FROM meals WHERE " + where + " ORDER BY id").params(params).query(Integer.class).list();
        for (int mealId : ids) {
            // Intake first: it points at the analysis, so the analysis cannot be deleted before it.
            jdbc.sql("DELETE FROM intake_records WHERE meal_id = ?").param(mealId).update();
            jdbc.sql("DELETE FROM meal_analyses WHERE meal_id = ?").param(mealId).update();
            jdbc.sql("UPDATE meals SET status = 'served' WHERE id = ?").param(mealId).update();
        }
        return new ResetMeals(ids, day);
    }

    @PostMapping("/api/dev/reset-weight")
    public Deleted resetWeight(@RequestParam(name = "resident_id", required = false) Integer residentId,
            @RequestParam(name = "log_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate) {
        return deleteLogs("weight_logs", residentId, logDate);
    }

    @PostMapping("/api/dev/reset-supplements")
    public Deleted resetSupplements(@RequestParam(name = "resident_id", required = false) Integer residentId,
            @RequestParam(name = "log_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate) {
        return deleteLogs("supplement_logs", residentId, logDate);
    }

    // The table name comes from the two calls above, never from the request.
    private Deleted deleteLogs(String table, Integer residentId, LocalDate logDate) {
        LocalDate day = logDate != null ? logDate : LocalDate.now(clock);
        List<Object> params = new ArrayList<>(List.of(day));
        String sql = "DELETE FROM " + table + " WHERE log_date = ?";
        if (residentId != null) {
            sql += " AND resident_id = ?";
            params.add(residentId);
        }
        return new Deleted(jdbc.sql(sql).params(params).update(), day);
    }
}

package com.nourish;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Checks that the Flyway files build the 9 tables and load the demo data.
 *
 * It starts a real PostgreSQL in Docker (see TestcontainersConfiguration), so Docker must be
 * running. "Today" is pinned to the day the contract was recorded, so the demo data's dates
 * can be compared with the recorded responses.
 */
@SpringBootTest(properties = "nourish.today=2026-12-11")
@Import(TestcontainersConfiguration.class)
class DatabaseTest {

    @Autowired
    JdbcTemplate jdbc;

    // The numbers come from the Python database after seeding (contract/dump_seed.py).
    @Test
    void demoDataHasTheSameRowCountsAsPython() {
        var expected = Map.of(
                "residents", 3, "menu_items", 23, "supplements", 6, "meals", 279, "meal_items", 837,
                "intake_records", 802, "weight_logs", 90, "supplement_logs", 90, "meal_analyses", 0);

        expected.forEach((table, count) ->
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class))
                        .as(table).isEqualTo(count));
    }

    @Test
    void demoDatesAreCountedBackFromTheSeedDate() {
        assertThat(jdbc.queryForObject("SELECT MAX(meal_date) FROM meals", LocalDate.class))
                .isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(jdbc.queryForObject("SELECT MIN(meal_date) FROM meals", LocalDate.class))
                .isEqualTo(LocalDate.of(2026, 11, 11));
    }

    // Meal 1 is resident 1's breakfast today. Its items must be the same ids as in
    // contract/responses/08-meal-1.json (7, 6, 10, 5, shown there in menu order).
    @Test
    void meal1HasTheSameItemsAsPython() {
        List<Integer> ids = jdbc.queryForList(
                "SELECT menu_item_id FROM meal_items WHERE meal_id = 1 ORDER BY menu_item_id", Integer.class);

        assertThat(ids).containsExactly(5, 6, 7, 10);
        assertThat(jdbc.queryForObject("SELECT status FROM meals WHERE id = 1", String.class)).isEqualTo("served");
    }

    // The demo data supplied its own ids, so each counter must have been moved past them.
    // Otherwise the next new row would try to reuse id 1 and fail. Reading last_value does not
    // use up a number, so other tests are not affected.
    @Test
    void idCountersAreMovedPastTheDemoData() {
        assertThat(jdbc.queryForObject("SELECT last_value FROM meals_id_seq", Long.class)).isEqualTo(279L);
        assertThat(jdbc.queryForObject("SELECT last_value FROM weight_logs_id_seq", Long.class)).isEqualTo(90L);
        assertThat(jdbc.queryForObject("SELECT last_value FROM supplement_logs_id_seq", Long.class)).isEqualTo(90L);
    }
}

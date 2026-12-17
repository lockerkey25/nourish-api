package com.nourish.meal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Reads meals and the menu from the database. */
@Repository
public class MealRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public MealRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** A meal with its foods. The foods are ordered by food group then name, like Python. */
    public Optional<Meal> find(int mealId) {
        return jdbc.sql("SELECT id, resident_id, meal_date, meal_type, status FROM meals WHERE id = ?")
                .param(mealId)
                .query((rs, row) -> new Meal(
                        rs.getInt("id"), rs.getInt("resident_id"), rs.getObject("meal_date", LocalDate.class),
                        rs.getString("meal_type"), rs.getString("status"), itemsOf(mealId)))
                .optional();
    }

    /** A resident's meals on one day, breakfast first. */
    public List<Meal> findForResident(int residentId, LocalDate date) {
        List<Integer> ids = jdbc.sql("""
                        SELECT id FROM meals WHERE resident_id = ? AND meal_date = ?
                        ORDER BY CASE meal_type WHEN 'breakfast' THEN 0 WHEN 'lunch' THEN 1 ELSE 2 END
                        """)
                .param(residentId).param(date).query(Integer.class).list();
        return ids.stream().map(id -> find(id).orElseThrow()).toList();
    }

    /** Meals of one type on one day that are served but not confirmed, in room order. */
    public List<UnloggedMeal> unlogged(String mealType, LocalDate date) {
        return jdbc.sql("""
                        SELECT r.id AS resident_id, r.name, r.room, m.id AS meal_id, m.meal_type, m.meal_date
                        FROM meals m JOIN residents r ON r.id = m.resident_id
                        WHERE m.meal_type = ? AND m.meal_date = ? AND m.status = 'served'
                        ORDER BY r.room COLLATE "C"
                        """)
                .param(mealType).param(date)
                .query((rs, row) -> new UnloggedMeal(
                        rs.getInt("resident_id"), rs.getString("name"), rs.getString("room"),
                        rs.getInt("meal_id"), rs.getString("meal_type"), rs.getObject("meal_date", LocalDate.class)))
                .list();
    }

    private List<MenuItem> itemsOf(int mealId) {
        return jdbc.sql("""
                        SELECT mi.*, m.servings
                        FROM meal_items m JOIN menu_items mi ON mi.id = m.menu_item_id
                        WHERE m.meal_id = ?
                        ORDER BY mi.food_group COLLATE "C", mi.name COLLATE "C"
                        """)
                .param(mealId).query(this::mapItem).list();
    }

    /**
     * Replaces the foods of a meal. Every new food gets 1 serving.
     * @Transactional: the delete and the inserts succeed or fail together, so a bad menu item id
     * leaves the old foods in place.
     */
    @Transactional
    public void replaceItems(int mealId, List<Integer> menuItemIds) {
        jdbc.sql("DELETE FROM meal_items WHERE meal_id = ?").param(mealId).update();
        for (int menuItemId : menuItemIds) {
            jdbc.sql("INSERT INTO meal_items (meal_id, menu_item_id) VALUES (?, ?)")
                    .param(mealId).param(menuItemId).update();
        }
    }

    /** Staff have confirmed the intake of this meal. */
    public void markConfirmed(int mealId) {
        jdbc.sql("UPDATE meals SET status = 'confirmed' WHERE id = ?").param(mealId).update();
    }

    /**
     * Saves the confirmed intake of a meal, replacing any earlier one.
     * aiPercent is what the AI estimated (null if there was no analysis or it skipped the item),
     * kept next to the staff number so the audit trail shows what was changed.
     */
    public void replaceIntake(int mealId, java.util.Map<Integer, Integer> percentByItem,
            java.util.Map<Integer, Integer> aiPercentByItem, Integer analysisId) {
        jdbc.sql("DELETE FROM intake_records WHERE meal_id = ?").param(mealId).update();
        percentByItem.forEach((menuItemId, percent) ->
                jdbc.sql("""
                                INSERT INTO intake_records (meal_id, menu_item_id, percent_eaten, ai_percent, analysis_id)
                                VALUES (?, ?, ?, ?, ?)
                                """)
                        .param(mealId).param(menuItemId).param(percent)
                        .param(nullableInt(aiPercentByItem.get(menuItemId)))
                        .param(nullableInt(analysisId)).update());
    }

    // JdbcClient cannot guess the type of a null. SqlParameterValue says "this is an INTEGER, maybe null".
    // (JdbcClient has no param(value, type) method, and Java quietly picks param(int index, Object value) instead.)
    private static org.springframework.jdbc.core.SqlParameterValue nullableInt(Integer value) {
        return new org.springframework.jdbc.core.SqlParameterValue(java.sql.Types.INTEGER, value);
    }

    /** Every food on the menu, ordered by food group then name. */
    public List<MenuItem> menu() {
        return jdbc.sql("SELECT * FROM menu_items ORDER BY food_group COLLATE \"C\", name COLLATE \"C\"")
                .query(this::mapItem).list();
    }

    // Turns one row into a MenuItem. The servings column only exists in the meal query.
    private MenuItem mapItem(ResultSet rs, int rowNumber) throws SQLException {
        boolean hasServings = hasColumn(rs, "servings");
        return new MenuItem(
                rs.getInt("id"), rs.getString("name"), rs.getString("food_group"), rs.getString("texture"),
                json.readValue(rs.getString("allergens"), new TypeReference<List<String>>() {}),
                rs.getDouble("kcal"), rs.getDouble("protein_g"), rs.getDouble("fat_g"),
                rs.getDouble("cholesterol_mg"), rs.getDouble("iron_mg"), rs.getDouble("calcium_mg"),
                rs.getDouble("sodium_mg"), rs.getDouble("sugar_g"), rs.getDouble("vitamin_c_mg"),
                rs.getDouble("vitamin_d_mcg"), rs.getDouble("vitamin_b12_mcg"),
                (Integer) rs.getObject("fdc_id"),
                hasServings ? rs.getDouble("servings") : null);
    }

    private static boolean hasColumn(ResultSet rs, String name) throws SQLException {
        var meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            if (meta.getColumnLabel(i).equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }
}

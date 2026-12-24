package com.nourish.history;

import com.nourish.baselines.Baselines;
import com.nourish.baselines.Target;
import com.nourish.nutrition.PythonMath;
import com.nourish.resident.Resident;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Works out the 30-day history. Ported from legacy-python/app/longterm.py.
 *
 * Rules decide what is flagged here. The AI is not involved: the alerts come from comparing
 * each nutrient's average with its target.
 *
 * The arithmetic follows the Python line by line, because the app expects the same numbers.
 */
@Service
public class IntakeHistoryService {

    /** The nutrient columns, in chart order. They are also the column names of menu_items. */
    static final List<String> NUTRIENTS = List.of("kcal", "protein_g", "fat_g", "cholesterol_mg", "sodium_mg",
            "iron_mg", "calcium_mg", "sugar_g", "vitamin_c_mg", "vitamin_d_mcg", "vitamin_b12_mcg");

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("kcal", "Calories"), Map.entry("protein_g", "Protein"), Map.entry("fat_g", "Fat"),
            Map.entry("cholesterol_mg", "Cholesterol"), Map.entry("sodium_mg", "Sodium"), Map.entry("iron_mg", "Iron"),
            Map.entry("calcium_mg", "Calcium"), Map.entry("sugar_g", "Sugar"), Map.entry("vitamin_c_mg", "Vitamin C"),
            Map.entry("vitamin_d_mcg", "Vitamin D"), Map.entry("vitamin_b12_mcg", "Vitamin B12"));

    static final int MEALS_PER_DAY = 3;
    /** A confirmed meal under this percent (weighted by calories) counts as missed. */
    static final int MISSED_BELOW_PCT = 25;

    private final JdbcClient jdbc;
    private final Clock clock;

    public IntakeHistoryService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** The label for a nutrient, for example "Calories". Also used by the health assessment. */
    public static String label(String nutrient) {
        return LABELS.getOrDefault(nutrient, nutrient);
    }

    public IntakeHistory history(Resident resident, int requestedDays) {
        int days = Math.max(1, Math.min(requestedDays, 90));
        LocalDate end = LocalDate.now(clock);
        List<LocalDate> dates = new ArrayList<>();
        Map<LocalDate, Integer> dayIndex = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = end.minusDays(days - 1 - i);
            dates.add(date);
            dayIndex.put(date, i);
        }

        // food[n][i] = the nutrient n eaten on day i, before rounding.
        Map<String, double[]> food = zeros(days);
        List<Set<Integer>> mealsOnDay = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            mealsOnDay.add(new HashSet<>());
        }
        // meal id -> {calories eaten, calories served, day index}
        Map<Integer, double[]> mealPct = new LinkedHashMap<>();

        // One row per food in each confirmed meal. Python's query had no ORDER BY, so SQLite
        // returned the rows in the order they were added (meal_items.id). The decimals are added up
        // in that order, and a different order can change the last digit, so the same order is asked for.
        jdbc.sql("""
                        SELECT m.id AS meal_id, m.meal_date, mi.*, ml.servings, ir.percent_eaten
                        FROM meals m
                        JOIN meal_items ml ON ml.meal_id = m.id
                        JOIN menu_items mi ON mi.id = ml.menu_item_id
                        JOIN intake_records ir ON ir.meal_id = m.id AND ir.menu_item_id = mi.id
                        WHERE m.resident_id = ? AND m.meal_date BETWEEN ? AND ? AND m.status = 'confirmed'
                        ORDER BY ml.id
                        """)
                .param(resident.id()).param(dates.get(0)).param(dates.get(days - 1))
                .query((rs, row) -> {
                    int i = dayIndex.get(rs.getObject("meal_date", LocalDate.class));
                    double scale = rs.getDouble("servings") * rs.getInt("percent_eaten") / 100;
                    for (String n : NUTRIENTS) {
                        food.get(n)[i] += rs.getDouble(n) * scale;
                    }
                    int mealId = rs.getInt("meal_id");
                    mealsOnDay.get(i).add(mealId);
                    double[] m = mealPct.computeIfAbsent(mealId, id -> new double[] {0.0, 0.0, i});
                    m[0] += rs.getDouble("kcal") * scale;
                    m[1] += rs.getDouble("kcal") * rs.getDouble("servings");
                    return null;
                }).list();

        // Supplements add to the same nutrients.
        Map<String, double[]> supplements = zeros(days);
        jdbc.sql("""
                        SELECT sl.log_date, sl.tablets, s.nutrient, s.amount_per_tablet
                        FROM supplement_logs sl JOIN supplements s ON s.id = sl.supplement_id
                        WHERE sl.resident_id = ? AND sl.log_date BETWEEN ? AND ?
                        ORDER BY sl.id
                        """)
                .param(resident.id()).param(dates.get(0)).param(dates.get(days - 1))
                .query((rs, row) -> {
                    double[] column = supplements.get(rs.getString("nutrient"));
                    if (column != null) {
                        column[dayIndex.get(rs.getObject("log_date", LocalDate.class))] += rs.getInt("tablets") * rs.getDouble("amount_per_tablet");
                    }
                    return null;
                }).list();

        Double[] weights = new Double[days];
        jdbc.sql("SELECT log_date, weight_kg FROM weight_logs WHERE resident_id = ? AND log_date BETWEEN ? AND ?")
                .param(resident.id()).param(dates.get(0)).param(dates.get(days - 1))
                .query((rs, row) -> {
                    weights[dayIndex.get(rs.getObject("log_date", LocalDate.class))] = rs.getDouble("weight_kg");
                    return null;
                }).list();

        // A day only counts if every meal was confirmed. A partial day is a gap, not "ate nothing".
        boolean[] complete = new boolean[days];
        int daysWithFullLogs = 0;
        for (int i = 0; i < days; i++) {
            complete[i] = mealsOnDay.get(i).size() >= MEALS_PER_DAY;
            if (complete[i]) {
                daysWithFullLogs++;
            }
        }
        int[] missedPerDay = new int[days];
        for (double[] m : mealPct.values()) {
            double eaten = m[0];
            double served = m[1];
            if (served != 0 && eaten / served * 100 < MISSED_BELOW_PCT) {
                missedPerDay[(int) m[2]]++;
            }
        }

        Map<String, List<Double>> foodOut = new LinkedHashMap<>();
        Map<String, List<Double>> totalOut = new LinkedHashMap<>();
        for (String n : NUTRIENTS) {
            List<Double> foodDays = new ArrayList<>();
            List<Double> totalDays = new ArrayList<>();
            for (int i = 0; i < days; i++) {
                foodDays.add(complete[i] ? round(n, food.get(n)[i]) : null);
                totalDays.add(complete[i] ? round(n, food.get(n)[i] + supplements.get(n)[i]) : null);
            }
            foodOut.put(n, foodDays);
            totalOut.put(n, totalDays);
        }

        // The newest weight that is not empty (the list is oldest first).
        Double latestWeight = null;
        for (Double w : weights) {
            if (w != null) {
                latestWeight = w;
            }
        }
        Map<String, Target> targets = Baselines.targets(resident.forTargets(), latestWeight, LocalDate.now(clock));

        Map<String, Double> average = new LinkedHashMap<>();
        for (String n : NUTRIENTS) {
            double[] values = totalOut.get(n).stream().filter(v -> v != null).mapToDouble(Double::doubleValue).toArray();
            average.put(n, values.length == 0 ? null : round(n, PythonMath.sum(values) / values.length));
        }

        // Compare each nutrient's average with its target: severe, warning or fine.
        List<String> severe = new ArrayList<>();
        List<String> warning = new ArrayList<>();
        for (String n : NUTRIENTS) {
            Double a = average.get(n);
            if (a == null) {
                continue;
            }
            Target target = targets.get(n);
            Double lo = target == null ? null : target.min();
            Double hi = target == null ? null : target.max();
            String label = label(n);
            if (lo != null && a < lo * 0.75) {
                severe.add(label + " low");
            } else if (hi != null && a > hi * 1.2) {
                severe.add(label + " high");
            } else if (lo != null && a < lo * 0.9) {
                warning.add(label + " low");
            } else if (hi != null && a > hi) {
                warning.add(label + " high");
            }
        }

        // Weight has its own rule: it can fall even when the logged meals look fine.
        if (WeightTrend.significantLoss(java.util.Arrays.asList(weights))) {
            severe.add("Weight loss");
        }

        List<Integer> mealsLogged = mealsOnDay.stream().map(Set::size).toList();
        List<Integer> mealsMissed = new ArrayList<>();
        int missedTotal = 0;
        for (int count : missedPerDay) {
            mealsMissed.add(count);
            missedTotal += count;
        }

        return new IntakeHistory(resident.id(), dates, NUTRIENTS, foodOut, totalOut, targets,
                java.util.Arrays.asList(weights), mealsLogged, mealsMissed,
                new IntakeHistory.Summary(daysWithFullLogs, missedTotal, average, severe, warning));
    }

    // Vitamins are rounded to 2 decimals (the amounts are tiny), everything else to 1.
    private static double round(String nutrient, double value) {
        return PythonMath.round(value, nutrient.contains("vitamin") ? 2 : 1);
    }

    private static Map<String, double[]> zeros(int days) {
        Map<String, double[]> result = new LinkedHashMap<>();
        for (String n : NUTRIENTS) {
            result.put(n, new double[days]);
        }
        return result;
    }
}

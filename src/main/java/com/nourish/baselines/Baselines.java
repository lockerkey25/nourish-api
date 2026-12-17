package com.nourish.baselines;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Daily nutrient targets for older adults, ported from legacy-python/app/baselines.py.
 *
 * Rules decide what gets flagged. These targets are the rules: later code compares what a
 * resident actually ate against them. The AI is not involved.
 *
 * No Spring and no database. Data goes in, targets come out.
 *
 * "TODAY" IS ALWAYS PASSED IN
 * Age depends on today's date. If this class asked the computer clock itself, a test
 * would give a different answer next year. So callers pass the date in, and tests use
 * the day the contract was recorded (2026-12-11). Python had the same optional argument.
 *
 * The values are approximate US figures and need a dietitian's review before real use.
 */
public final class Baselines {

    private Baselines() {} // only static methods, so nobody needs to create one

    /** Whole years old on the given day. A birthday that has not happened yet this year does not count. */
    public static int ageYears(LocalDate dob, LocalDate today) {
        boolean birthdayStillToCome = today.getMonthValue() < dob.getMonthValue()
                || (today.getMonthValue() == dob.getMonthValue() && today.getDayOfMonth() < dob.getDayOfMonth());
        return today.getYear() - dob.getYear() - (birthdayStillToCome ? 1 : 0);
    }

    /**
     * True if any keyword appears in the resident's free-text conditions.
     *
     * "String... keywords" means "any number of strings": hasCondition(list, "kidney", "ckd")
     * and hasCondition(list, "diabet") both work. Inside the method it is an array.
     *
     * The conditions are joined into one lowercase text first, then each keyword is searched
     * for inside it. Keywords must be given in lowercase. A keyword can match inside a longer
     * word ("ckd" in "backdrop"), exactly as in Python.
     */
    public static boolean hasCondition(List<String> conditions, String... keywords) {
        String text = String.join(" ", conditions).toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The daily target for each nutrient, keyed by the same names the API uses
     * ("kcal", "protein_g", ...).
     *
     * @param weightKg the latest weight, or null if none is recorded. Protein is worked out
     *                 per kilogram, so with no weight (or 0) it assumes 65 kg.
     * @param today    passed in so tests are not affected by the real date
     */
    public static Map<String, Target> targets(ResidentProfile resident, Double weightKg, LocalDate today) {
        boolean female = resident.sex().equals("female");
        String group = ageGroup(resident.dob(), today);
        double w = (weightKg == null || weightKg == 0) ? 65.0 : weightKg;

        // LinkedHashMap keeps the order we add things in. Python's dict does too.
        Map<String, Target> t = new LinkedHashMap<>();
        t.put("kcal",            new Target(female ? 1600.0 : 2000.0, null)); // sedentary estimate
        t.put("protein_g",       new Target(w * 1.0, null));                  // about 1 g per kg for older adults
        t.put("calcium_mg",      new Target(female || group.equals("71+") ? 1200.0 : 1000.0, 2000.0));
        t.put("vitamin_d_mcg",   new Target(group.equals("71+") ? 20.0 : 15.0, 100.0));
        t.put("vitamin_b12_mcg", new Target(2.4, null));
        t.put("iron_mg",         new Target(8.0, 45.0));
        t.put("vitamin_c_mg",    new Target(female ? 75.0 : 90.0, 2000.0));
        t.put("sodium_mg",       new Target(null, 2300.0));
        t.put("cholesterol_mg",  new Target(null, 300.0));
        t.put("sugar_g",         new Target(null, 50.0));                     // rough cap, an estimate

        // A low-sodium diet, or a heart or blood pressure condition, means a lower sodium cap.
        // "put" with a key that exists replaces the old value.
        if (resident.dietFlags().contains("low_sodium")
                || hasCondition(resident.conditions(), "hypertension", "heart failure")) {
            t.put("sodium_mg", new Target(null, 1500.0));
        }

        // Kidney disease reverses the usual advice: limit protein, never push it.
        // These two numbers are deliberately not rounded: 67.9 x 0.8 is 54.32000000000001, and the
        // recorded Python answer has exactly that.
        if (hasCondition(resident.conditions(), "kidney", "ckd")) {
            t.put("protein_g", new Target(w * 0.6, w * 0.8));
        }
        return t;
    }

    /**
     * "51-70" or "71+".
     * Python has no lower limit, so anyone 70 or under is "51-70". Copied as it is.
     */
    public static String ageGroup(LocalDate dob, LocalDate today) {
        return ageYears(dob, today) <= 70 ? "51-70" : "71+";
    }
}

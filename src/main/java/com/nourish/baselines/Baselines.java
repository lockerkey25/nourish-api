package com.nourish.baselines;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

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
     * "51-70" or "71+".
     * Python has no lower limit, so anyone 70 or under is "51-70". Copied as it is.
     */
    public static String ageGroup(LocalDate dob, LocalDate today) {
        return ageYears(dob, today) <= 70 ? "51-70" : "71+";
    }
}

package com.nourish.resident;

import com.nourish.baselines.ResidentProfile;
import java.time.LocalDate;
import java.util.List;

/**
 * A resident, as stored in the database and as sent to the app.
 * The field names become snake_case in JSON (dietFlags -> diet_flags, heightCm -> height_cm).
 *
 * Other parts of the app need only some of these facts, so this can make the smaller records
 * they use: rules.Resident for the diet rules and baselines.ResidentProfile for the targets.
 */
public record Resident(
        int id,
        String name,
        String room,
        String texture,
        List<String> dietFlags,
        List<String> allergies,
        List<String> preferences,
        String sex,
        LocalDate dob,
        double heightCm,
        List<String> conditions,
        List<Medication> medications) {

    /** One medicine: its name and how much is given per day, as free text such as "70mg (weekly)". */
    public record Medication(String name, String dosePerDay) {}

    /** The few facts the diet rules need. */
    public com.nourish.rules.Resident forDietRules() {
        return new com.nourish.rules.Resident(name, texture, dietFlags, allergies);
    }

    /** The few facts the nutrient targets need. */
    public ResidentProfile forTargets() {
        return new ResidentProfile(sex, dob, conditions, dietFlags);
    }
}

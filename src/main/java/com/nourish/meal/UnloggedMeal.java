package com.nourish.meal;

import java.time.LocalDate;

/** A meal that was served but that staff have not confirmed yet, with who it is for. */
public record UnloggedMeal(int residentId, String name, String room, int mealId, String mealType, LocalDate mealDate) {}

package com.nourish.nutrition;

/**
 * One food on a meal tray, with what we need to work out its nutrients.
 *
 * In Python this was a plain dict (item["kcal"], item["servings"], item["id"]).
 * Java wants the shape written down, so this record is that shape.
 *
 * @param id         the menu item's id, so a percent eaten can be matched to it
 * @param perServing the nutrient values in ONE standard serving
 * @param servings   how many servings were put on the tray (1.0 is a normal portion)
 */
public record ServedItem(int id, Nutrients perServing, double servings) {}

package com.nourish.nutrition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * The JSON field names must be exactly what the phone app reads, for example "vitamin_c_mg".
 *
 * Jackson's snake_case setting does not split two capital letters in a row, so the Java name
 * vitaminCMg would become "vitamin_cmg". Those fields need an explicit name.
 *
 * A plain unit test: it builds a JsonMapper with the same setting as application.properties
 * (spring.jackson.property-naming-strategy=SNAKE_CASE). The route tests check the real one.
 */
class NutrientsJsonTest {

    private final JsonMapper json = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();

    @Test
    void everyFieldHasTheNameTheAppExpects() {
        JsonNode node = json.valueToTree(Nutrients.ZERO);
        List<String> names = new ArrayList<>(node.propertyNames());

        assertThat(names).containsExactlyInAnyOrder(
                "kcal", "protein_g", "fat_g", "cholesterol_mg", "iron_mg", "calcium_mg",
                "sodium_mg", "sugar_g", "vitamin_c_mg", "vitamin_d_mcg", "vitamin_b12_mcg");
    }
}

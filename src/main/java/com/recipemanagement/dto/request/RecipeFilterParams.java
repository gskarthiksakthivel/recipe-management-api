package com.recipemanagement.dto.request;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.List;

/**
 * Captures the optional query parameters for the recipe list / filter endpoint.
 *
 * <p>Wrapper types (Boolean, Integer) are used deliberately so that {@code null}
 * means "not filtered" and the corresponding Specification predicate is skipped.
 * A primitive {@code boolean} would default to {@code false} and always filter.
 *
 * <p>Bound via {@code @ModelAttribute} in the controller so Spring MVC maps
 * each query param to the matching field by name.
 *
 * <p>Multi-value example: {@code ?excludeIngredients=potato&excludeIngredients=cream}
 */
@Data
public class RecipeFilterParams {

    /** When present, returns only vegetarian or non-vegetarian recipes. */
    private Boolean vegetarian;

    /**
     * When present, returns only recipes with this exact number of servings.
     * Must be at least 1 — a recipe cannot serve zero people.
     */
    @Min(value = 1, message = "Servings filter must be at least 1")
    private Integer servings;

    /**
     * When present, excludes any recipe that contains at least one of the
     * listed ingredients (case-insensitive).
     */
    private List<String> excludeIngredients;
}

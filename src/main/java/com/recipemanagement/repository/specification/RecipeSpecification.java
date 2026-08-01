package com.recipemanagement.repository.specification;

import com.recipemanagement.domain.Recipe;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/**
 * Factory for composable JPA {@link Specification} predicates.
 *
 * <p>Each method returns a single-criterion Specification that can be combined
 * with {@code Specification.where(...).and(...)} for AND-logic multi-filter queries.
 * This avoids building JPQL strings and keeps filter logic independently testable.
 */
public final class RecipeSpecification {

    private RecipeSpecification() {}

    /**
     * Filters recipes by exact vegetarian flag.
     */
    public static Specification<Recipe> isVegetarian(boolean vegetarian) {
        return (root, query, cb) ->
                cb.equal(root.get("vegetarian"), vegetarian);
    }

    /**
     * Filters recipes by exact number of servings.
     * Assessment example: "recipes for 4 people" implies exact match, not a range.
     */
    public static Specification<Recipe> hasServings(int servings) {
        return (root, query, cb) ->
                cb.equal(root.get("servings"), servings);
    }

    /**
     * Excludes any recipe that contains at least one of the specified ingredients.
     *
     * <p>Uses a correlated {@code NOT EXISTS} subquery rather than {@code NOT IN}
     * to avoid known performance degradation when the subquery result set is large.
     *
     * <p>Comparison is case-insensitive so "Potato", "potato", and "POTATO" are
     * treated as the same exclusion.
     *
     * @param excluded list of ingredient names to exclude (must not be null or empty)
     */
    public static Specification<Recipe> excludesIngredients(List<String> excluded) {
        return (root, query, cb) -> {
            if (excluded == null || excluded.isEmpty()) {
                return cb.conjunction(); // no-op predicate
            }

            List<String> lowerCased = excluded.stream()
                    .map(s -> s.trim().toLowerCase())
                    .toList();

            /*
             * SQL intent:
             *   WHERE NOT EXISTS (
             *       SELECT 1
             *       FROM   recipe_ingredients ri
             *       WHERE  ri.recipe_id = r.id
             *         AND  LOWER(ri.ingredient) IN (:excluded)
             *   )
             *
             * correlate(root) ties the subquery root to the outer query's recipe row,
             * so Hibernate generates a correlated subquery instead of a separate FROM.
             */
            // query is null when Spring Data calls this spec for a count query that
            // doesn't support subqueries — return a safe no-op in that case.
            if (query == null) {
                return cb.conjunction();
            }
            Subquery<Integer> sub = query.subquery(Integer.class);
            Root<Recipe> correlated = sub.correlate(root);
            Join<Recipe, String> ingredientJoin = correlated.join("ingredients");

            sub.select(cb.literal(1))
               .where(cb.lower(ingredientJoin).in(lowerCased));

            return cb.not(cb.exists(sub));
        };
    }
}

package com.recipemanagement.repository;

import com.recipemanagement.domain.Recipe;
import com.recipemanagement.repository.specification.RecipeSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.jpa.domain.Specification;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest  // uses H2 in-memory with Hibernate DDL — no Flyway, no profile needed
class RecipeSpecificationTest {

    @Autowired RecipeRepository repository;

    @Test
    @DisplayName("isVegetarian filters only vegetarian recipes")
    void isVegetarian_filtersCorrectly() {
        save(recipe("Veg A", 2, true,  Set.of("lettuce")));
        save(recipe("Meat B", 2, false, Set.of("beef")));

        List<Recipe> result = repository.findAll(RecipeSpecification.isVegetarian(true));

        assertThat(result).allMatch(Recipe::isVegetarian);
        assertThat(result).extracting(Recipe::getName).contains("Veg A").doesNotContain("Meat B");
    }

    @Test
    @DisplayName("hasServings filters exact serving count")
    void hasServings_filtersCorrectly() {
        save(recipe("Four Servings",  4, true, Set.of("rice")));
        save(recipe("Two Servings",   2, true, Set.of("rice")));

        List<Recipe> result = repository.findAll(RecipeSpecification.hasServings(4));

        assertThat(result).allMatch(r -> r.getServings() == 4);
        assertThat(result).extracting(Recipe::getName).contains("Four Servings");
    }

    @Test
    @DisplayName("excludesIngredients removes recipes containing any listed ingredient (case-insensitive)")
    void excludesIngredients_excludesCorrectly() {
        save(recipe("Has Potato",  2, true, Set.of("Potato", "onion")));
        save(recipe("No Potato",   2, true, Set.of("rice", "onion")));

        List<Recipe> result = repository.findAll(
                RecipeSpecification.excludesIngredients(List.of("potato")));

        assertThat(result).extracting(Recipe::getName)
                .doesNotContain("Has Potato")
                .contains("No Potato");
    }

    @Test
    @DisplayName("combined specs work with AND logic")
    void combinedSpec_andLogic() {
        save(recipe("Veg 4",     4, true,  Set.of("tomato")));
        save(recipe("Veg 2",     2, true,  Set.of("tomato")));
        save(recipe("Meat 4",    4, false, Set.of("beef")));
        save(recipe("Veg 4 P",   4, true,  Set.of("potatoes")));

        Specification<Recipe> spec = Specification
                .where(RecipeSpecification.isVegetarian(true))
                .and(RecipeSpecification.hasServings(4))
                .and(RecipeSpecification.excludesIngredients(List.of("potatoes")));

        List<Recipe> result = repository.findAll(spec);

        assertThat(result).extracting(Recipe::getName)
                .containsExactly("Veg 4")
                .doesNotContain("Veg 2", "Meat 4", "Veg 4 P");
    }

    @Test
    @DisplayName("excludesIngredients with empty list returns all recipes")
    void excludesIngredients_emptyList_returnsAll() {
        save(recipe("Any", 2, true, Set.of("anything")));

        long before = repository.count();
        List<Recipe> result = repository.findAll(
                RecipeSpecification.excludesIngredients(List.of()));

        assertThat(result).hasSize((int) before);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private void save(Recipe r) {
        repository.save(r);
    }

    private Recipe recipe(String name, int servings, boolean veg, Set<String> ingredients) {
        return Recipe.builder()
                .name(name)
                .instructions("Test instructions")
                .servings(servings)
                .vegetarian(veg)
                .createdBy("test@example.com")
                .ingredients(new LinkedHashSet<>(ingredients))
                .contributors(new LinkedHashSet<>())
                .build();
    }
}

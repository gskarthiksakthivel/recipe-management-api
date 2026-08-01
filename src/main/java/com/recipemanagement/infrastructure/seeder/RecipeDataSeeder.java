package com.recipemanagement.infrastructure.seeder;

import com.recipemanagement.config.RecipeSeedProperties;
import com.recipemanagement.domain.Recipe;
import com.recipemanagement.repository.RecipeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Seeds 10 diverse recipes on first startup.
 *
 * <p>The check {@code repository.count() == 0} makes seeding idempotent —
 * restarting the application against a populated database is a no-op.
 * The 10 recipes cover all filter axes: vegetarian/non-vegetarian,
 * varying servings, and a wide ingredient spread for filter testing.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecipeDataSeeder implements ApplicationRunner {

    private final RecipeRepository repository;
    private final RecipeSeedProperties seedProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedProperties.enabled()) {
            log.info("Recipe seeding skipped — app.seed.enabled=false");
            return;
        }
        if (repository.count() > 0) {
            log.info("Database already seeded — skipping recipe seeding.");
            return;
        }

        List<Recipe> recipes = List.of(
            recipe("Spaghetti Bolognese",
                   "Fry onion and garlic. Brown the minced beef. Add tomatoes and simmer 30 min. Cook pasta al dente. Combine and serve.",
                   4, false,
                   Set.of("spaghetti", "minced beef", "onion", "garlic", "tomatoes", "olive oil"),
                   "alice@example.com"),

            recipe("Margherita Pizza",
                   "Stretch dough on a floured surface. Spread tomato sauce. Top with mozzarella and basil. Bake at 250°C for 10 min.",
                   2, true,
                   Set.of("pizza dough", "tomato sauce", "mozzarella", "basil", "olive oil"),
                   "bob@example.com"),

            recipe("Chicken Caesar Salad",
                   "Grill chicken breast. Toss romaine lettuce with Caesar dressing and croutons. Top with chicken and parmesan.",
                   2, false,
                   Set.of("chicken breast", "romaine lettuce", "caesar dressing", "croutons", "parmesan"),
                   "carol@example.com"),

            recipe("Vegetable Stir-Fry",
                   "Heat wok on high. Stir-fry broccoli, peppers and mushrooms for 5 min. Add soy sauce and sesame oil. Serve with rice.",
                   3, true,
                   Set.of("broccoli", "red pepper", "mushrooms", "soy sauce", "sesame oil", "rice"),
                   "dave@example.com"),

            recipe("Beef Tacos",
                   "Season and cook minced beef with cumin and chilli. Warm tortillas. Fill with beef, salsa, cheese and sour cream.",
                   4, false,
                   Set.of("minced beef", "tortillas", "salsa", "cheddar", "sour cream", "cumin", "chilli"),
                   "eve@example.com"),

            recipe("Mushroom Risotto",
                   "Sauté shallots in butter. Add arborio rice and white wine. Ladle hot stock gradually, stirring. Fold in mushrooms and parmesan.",
                   4, true,
                   Set.of("arborio rice", "mushrooms", "shallots", "butter", "white wine", "vegetable stock", "parmesan"),
                   "frank@example.com"),

            recipe("Greek Salad",
                   "Chop tomatoes, cucumber and red onion. Add olives and feta. Dress with olive oil, lemon and oregano.",
                   2, true,
                   Set.of("tomatoes", "cucumber", "red onion", "olives", "feta", "olive oil", "lemon", "oregano"),
                   "grace@example.com"),

            recipe("Potato and Leek Soup",
                   "Sweat leeks in butter. Add diced potatoes and stock. Simmer 20 min. Blend until smooth. Season and finish with cream.",
                   4, true,
                   Set.of("potatoes", "leeks", "butter", "vegetable stock", "cream"),
                   "henry@example.com"),

            recipe("Salmon Teriyaki",
                   "Marinate salmon in teriyaki sauce for 30 min. Pan-fry skin-side down 4 min, flip and glaze. Serve with steamed rice.",
                   2, false,
                   Set.of("salmon fillet", "teriyaki sauce", "rice", "spring onion", "sesame seeds"),
                   "iris@example.com"),

            recipe("Lentil Dahl",
                   "Fry onion, garlic and ginger. Add red lentils, coconut milk and spices. Simmer 25 min until thick. Serve with naan.",
                   6, true,
                   Set.of("red lentils", "onion", "garlic", "ginger", "coconut milk", "cumin", "turmeric", "naan"),
                   "jack@example.com")
        );

        repository.saveAll(recipes);
        log.info("Seeded {} recipes into the database.", recipes.size());
    }

    private Recipe recipe(String name, String instructions, int servings,
                          boolean vegetarian, Set<String> ingredients, String createdBy) {
        return Recipe.builder()
                .name(name)
                .instructions(instructions)
                .servings(servings)
                .vegetarian(vegetarian)
                .ingredients(new LinkedHashSet<>(ingredients))
                .contributors(new LinkedHashSet<>())
                .createdBy(createdBy)
                .build();
    }
}

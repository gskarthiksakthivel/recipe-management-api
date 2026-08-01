package com.recipemanagement.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecipeResponse {

    private UUID id;
    private String name;
    private String instructions;
    private int servings;
    private boolean vegetarian;

    /** Ingredients as a flat list of strings. */
    private Set<String> ingredients;

    /** The email address of the user who originally created this recipe. */
    private String createdBy;

    /**
     * E-mail addresses of every user who has updated this recipe.
     * Deduplicated — the same user updating multiple times appears only once.
     */
    private Set<String> contributors;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

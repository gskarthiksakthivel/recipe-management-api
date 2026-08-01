package com.recipemanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

import java.util.LinkedHashSet;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRecipeRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 255, message = "Name must not exceed 255 characters")
    private String name;

    @NotBlank(message = "Instructions are required")
    private String instructions;

    @Min(value = 1, message = "Servings must be at least 1")
    private int servings;

    private boolean vegetarian;

    @NotNull(message = "Ingredients list must not be null")
    @Builder.Default
    private Set<@NotBlank(message = "Ingredient name must not be blank") String> ingredients
            = new LinkedHashSet<>();

    @NotBlank(message = "Creator email is required")
    @Email(message = "Creator email must be a valid email address")
    private String createdBy;
}

package com.recipemanagement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.seed")
public record RecipeSeedProperties(boolean enabled) {
}

package com.recipemanagement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI recipeManagementOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Recipe Management API")
                        .description("""
                                REST API for managing favourite recipes.

                                Supports full CRUD operations and filtering by:
                                - Vegetarian status
                                - Number of servings
                                - Excluded ingredients
                                """)
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Recipe Management Team")));
    }
}

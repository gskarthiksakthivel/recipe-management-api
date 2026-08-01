package com.recipemanagement.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RecipeControllerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("recipedb_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.url",      postgres::getJdbcUrl);
        registry.add("spring.flyway.user",     postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
    }

    @Autowired MockMvc      mockMvc;
    @Autowired ObjectMapper objectMapper;

    private static final String BASE = "/api/v1/recipes";

    // ── POST /api/v1/recipes ───────────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("POST creates recipe and returns 201 with Location header")
    void create_returns201() throws Exception {
        CreateRecipeRequest req = CreateRecipeRequest.builder()
                .name("Test Pasta")
                .instructions("Cook pasta. Add sauce.")
                .servings(2)
                .vegetarian(true)
                .ingredients(Set.of("pasta", "tomato sauce"))
                .createdBy("chef@example.com")
                .build();

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Test Pasta"))
                .andExpect(jsonPath("$.vegetarian").value(true))
                .andExpect(jsonPath("$.createdBy").value("chef@example.com"))
                .andExpect(jsonPath("$.contributors").isArray());
    }

    @Test
    @Order(2)
    @DisplayName("POST returns 400 when required fields are missing")
    void create_invalidRequest_returns400() throws Exception {
        String bad = "{}";

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    @Order(3)
    @DisplayName("POST returns 400 when creator email is malformed")
    void create_invalidEmail_returns400() throws Exception {
        CreateRecipeRequest req = CreateRecipeRequest.builder()
                .name("X").instructions("Y").servings(1)
                .vegetarian(false).ingredients(Set.of())
                .createdBy("not-an-email")
                .build();

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.createdBy").exists());
    }

    // ── GET /api/v1/recipes/{id} ───────────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("GET /{id} returns 404 for unknown ID")
    void findById_notFound_returns404() throws Exception {
        mockMvc.perform(get(BASE + "/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recipe Not Found"));
    }

    @Test
    @Order(5)
    @DisplayName("GET /{id} returns 200 for existing recipe")
    void findById_found_returns200() throws Exception {
        String id = createRecipeAndGetId("Soup", "Boil water. Add veg.", 2, true,
                Set.of("water", "carrots"), "cook@example.com");

        mockMvc.perform(get(BASE + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Soup"));
    }

    // ── GET /api/v1/recipes (filters) ─────────────────────────────────────────

    @Test
    @Order(6)
    @DisplayName("Startup seeder has loaded 10 recipes")
    void seeder_loaded10Recipes() throws Exception {
        mockMvc.perform(get(BASE + "?size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(greaterThanOrEqualTo(10)));
    }

    @Test
    @Order(7)
    @DisplayName("GET ?vegetarian=true returns only vegetarian recipes")
    void filter_vegetarianTrue() throws Exception {
        mockMvc.perform(get(BASE + "?vegetarian=true&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].vegetarian", everyItem(equalTo(true))));
    }

    @Test
    @Order(8)
    @DisplayName("GET ?servings=4 returns only recipes with exactly 4 servings")
    void filter_servings() throws Exception {
        mockMvc.perform(get(BASE + "?servings=4&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].servings", everyItem(equalTo(4))));
    }

    @Test
    @Order(9)
    @DisplayName("GET ?excludeIngredients=potatoes excludes recipes containing potatoes")
    void filter_excludeIngredients() throws Exception {
        mockMvc.perform(get(BASE + "?excludeIngredients=potatoes&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.content[*].ingredients[*]",
                        not(hasItem(equalToIgnoringCase("potatoes")))));
    }

    @Test
    @Order(10)
    @DisplayName("GET with no matching filters returns empty page, not 404")
    void filter_noMatches_returns200EmptyPage() throws Exception {
        mockMvc.perform(get(BASE + "?servings=9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @Order(11)
    @DisplayName("Combined filter: vegetarian=true AND servings=4 AND excludeIngredients=potatoes")
    void filter_combined() throws Exception {
        mockMvc.perform(get(BASE + "?vegetarian=true&servings=4&excludeIngredients=potatoes&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].vegetarian", everyItem(equalTo(true))))
                .andExpect(jsonPath("$.content[*].servings",   everyItem(equalTo(4))));
    }

    // ── PUT /api/v1/recipes/{id} ───────────────────────────────────────────────

    @Test
    @Order(12)
    @DisplayName("PUT updates recipe and appends contributor email")
    void update_appendsContributor() throws Exception {
        String id = createRecipeAndGetId("Old Name", "Old instructions", 2, false,
                Set.of("egg"), "creator@example.com");

        UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                .name("New Name")
                .instructions("New instructions")
                .servings(4)
                .vegetarian(true)
                .ingredients(Set.of("mushroom"))
                .updatedBy("updater@example.com")
                .build();

        mockMvc.perform(put(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.servings").value(4))
                .andExpect(jsonPath("$.contributors", hasItem("updater@example.com")))
                .andExpect(jsonPath("$.createdBy").value("creator@example.com")); // immutable
    }

    @Test
    @Order(13)
    @DisplayName("PUT same contributor twice — appears only once in contributors")
    void update_sameContributorTwice() throws Exception {
        String id = createRecipeAndGetId("Dup Test", "Instructions", 2, false,
                Set.of("salt"), "owner@example.com");

        UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                .name("Dup Test").instructions("Instructions").servings(2)
                .vegetarian(false).ingredients(Set.of("salt"))
                .updatedBy("editor@example.com").build();

        mockMvc.perform(put(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        mockMvc.perform(put(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contributors.length()").value(1));
    }

    @Test
    @Order(14)
    @DisplayName("PUT returns 404 for unknown ID")
    void update_notFound_returns404() throws Exception {
        UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                .name("X").instructions("Y").servings(1)
                .vegetarian(false).ingredients(Set.of())
                .updatedBy("u@example.com").build();

        mockMvc.perform(put(BASE + "/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    // ── DELETE /api/v1/recipes/{id} ────────────────────────────────────────────

    @Test
    @Order(15)
    @DisplayName("DELETE returns 204 and recipe is no longer retrievable")
    void delete_returns204() throws Exception {
        String id = createRecipeAndGetId("To Delete", "Instructions", 1, false,
                Set.of("nothing"), "user@example.com");

        mockMvc.perform(delete(BASE + "/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(BASE + "/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(16)
    @DisplayName("DELETE returns 404 for unknown ID")
    void delete_notFound_returns404() throws Exception {
        mockMvc.perform(delete(BASE + "/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    // ── Helper ─────────────────────────────────────────────────────────────────

    private String createRecipeAndGetId(String name, String instructions, int servings,
                                        boolean vegetarian, Set<String> ingredients,
                                        String createdBy) throws Exception {
        CreateRecipeRequest req = CreateRecipeRequest.builder()
                .name(name).instructions(instructions).servings(servings)
                .vegetarian(vegetarian).ingredients(ingredients).createdBy(createdBy)
                .build();

        MvcResult result = mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asText();
    }
}

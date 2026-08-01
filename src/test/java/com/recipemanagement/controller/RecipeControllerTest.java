package com.recipemanagement.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipemanagement.controller.advice.GlobalExceptionHandler;
import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import com.recipemanagement.dto.response.RecipeResponse;
import com.recipemanagement.exception.ConcurrentUpdateException;
import com.recipemanagement.exception.RecipeNotFoundException;
import com.recipemanagement.service.RecipeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RecipeController.class)
@Import(GlobalExceptionHandler.class)
class RecipeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RecipeService recipeService;

    private final UUID recipeId = UUID.randomUUID();

    private RecipeResponse sampleResponse() {
        return RecipeResponse.builder()
                .id(recipeId)
                .name("Spaghetti Bolognese")
                .instructions("Cook pasta and sauce.")
                .servings(4)
                .vegetarian(false)
                .ingredients(Set.of("pasta", "minced beef", "tomato"))
                .createdBy("chef@example.com")
                .contributors(Set.of())
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();
    }

    // ── Create ────────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_returns201WithLocation() throws Exception {
        when(recipeService.create(any())).thenReturn(sampleResponse());

        String body = objectMapper.writeValueAsString(CreateRecipeRequest.builder()
                .name("Spaghetti Bolognese")
                .instructions("Cook pasta and sauce.")
                .servings(4)
                .vegetarian(false)
                .ingredients(Set.of("pasta", "minced beef", "tomato"))
                .createdBy("chef@example.com")
                .build());

        mockMvc.perform(post("/api/v1/recipes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/recipes/")))
                .andExpect(jsonPath("$.name").value("Spaghetti Bolognese"))
                .andExpect(jsonPath("$.servings").value(4));
    }

    @Test
    void create_blankName_returns400WithFieldError() throws Exception {
        String body = objectMapper.writeValueAsString(CreateRecipeRequest.builder()
                .name("")
                .instructions("Cook pasta.")
                .servings(2)
                .ingredients(Set.of("pasta"))
                .createdBy("chef@example.com")
                .build());

        mockMvc.perform(post("/api/v1/recipes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void create_invalidEmail_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(CreateRecipeRequest.builder()
                .name("Pasta")
                .instructions("Cook pasta.")
                .servings(2)
                .ingredients(Set.of("pasta"))
                .createdBy("not-a-valid-email")
                .build());

        mockMvc.perform(post("/api/v1/recipes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.createdBy").exists());
    }

    // ── FindById ──────────────────────────────────────────────────────────────

    @Test
    void findById_found_returns200() throws Exception {
        when(recipeService.findById(recipeId)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/v1/recipes/{id}", recipeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(recipeId.toString()))
                .andExpect(jsonPath("$.name").value("Spaghetti Bolognese"));
    }

    @Test
    void findById_notFound_returns404WithProblemDetail() throws Exception {
        when(recipeService.findById(recipeId)).thenThrow(new RecipeNotFoundException(recipeId));

        mockMvc.perform(get("/api/v1/recipes/{id}", recipeId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recipe Not Found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    // ── FindAll ───────────────────────────────────────────────────────────────

    @Test
    void findAll_noFilters_returns200WithPage() throws Exception {
        when(recipeService.findAll(any(), any()))
                .thenReturn(new PageImpl<>(List.of(sampleResponse()), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/recipes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].name").value("Spaghetti Bolognese"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ── Update ────────────────────────────────────────────────────────────────

    @Test
    void update_validRequest_returns200() throws Exception {
        when(recipeService.update(eq(recipeId), any())).thenReturn(sampleResponse());

        String body = objectMapper.writeValueAsString(UpdateRecipeRequest.builder()
                .name("Spaghetti Bolognese Updated")
                .instructions("Cook pasta and sauce.")
                .servings(4)
                .vegetarian(false)
                .ingredients(Set.of("pasta", "minced beef", "tomato"))
                .updatedBy("editor@example.com")
                .build());

        mockMvc.perform(put("/api/v1/recipes/{id}", recipeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Spaghetti Bolognese"));
    }

    @Test
    void update_notFound_returns404() throws Exception {
        when(recipeService.update(eq(recipeId), any())).thenThrow(new RecipeNotFoundException(recipeId));

        String body = objectMapper.writeValueAsString(UpdateRecipeRequest.builder()
                .name("Pasta")
                .instructions("Cook.")
                .servings(2)
                .ingredients(Set.of("pasta"))
                .updatedBy("editor@example.com")
                .build());

        mockMvc.perform(put("/api/v1/recipes/{id}", recipeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recipe Not Found"));
    }

    @Test
    void update_concurrentConflict_returns409() throws Exception {
        when(recipeService.update(eq(recipeId), any())).thenThrow(new ConcurrentUpdateException(recipeId));

        String body = objectMapper.writeValueAsString(UpdateRecipeRequest.builder()
                .name("Pasta")
                .instructions("Cook.")
                .servings(2)
                .ingredients(Set.of("pasta"))
                .updatedBy("editor@example.com")
                .build());

        mockMvc.perform(put("/api/v1/recipes/{id}", recipeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Concurrent Update Conflict"))
                .andExpect(jsonPath("$.status").value(409));
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_found_returns204() throws Exception {
        doNothing().when(recipeService).delete(recipeId);

        mockMvc.perform(delete("/api/v1/recipes/{id}", recipeId))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_notFound_returns404() throws Exception {
        doThrow(new RecipeNotFoundException(recipeId)).when(recipeService).delete(recipeId);

        mockMvc.perform(delete("/api/v1/recipes/{id}", recipeId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recipe Not Found"));
    }
}

package com.recipemanagement.controller;

import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.RecipeFilterParams;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import com.recipemanagement.dto.response.RecipeResponse;
import com.recipemanagement.service.RecipeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/recipes")
@RequiredArgsConstructor
@Tag(name = "Recipes", description = "CRUD and filtering operations for recipes")
public class RecipeController {

    private final RecipeService recipeService;

    @PostMapping
    @Operation(summary = "Create a recipe",
               responses = {
                   @ApiResponse(responseCode = "201", description = "Recipe created"),
                   @ApiResponse(responseCode = "400", description = "Validation error", content = @Content)
               })
    public ResponseEntity<RecipeResponse> create(@Valid @RequestBody CreateRecipeRequest request) {
        log.debug("POST /api/v1/recipes — creating recipe: name='{}', createdBy='{}'",
                request.getName(), request.getCreatedBy());
        RecipeResponse created = recipeService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        log.debug("POST /api/v1/recipes — recipe created [id={}]", created.getId());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a recipe by ID",
               responses = {
                   @ApiResponse(responseCode = "200", description = "Recipe found"),
                   @ApiResponse(responseCode = "404", description = "Recipe not found", content = @Content)
               })
    public ResponseEntity<RecipeResponse> findById(
            @Parameter(description = "Recipe UUID") @PathVariable UUID id) {
        log.debug("GET /api/v1/recipes/{}", id);
        return ResponseEntity.ok(recipeService.findById(id));
    }

    @GetMapping
    @Operation(summary = "List recipes with optional filters",
               description = """
                   All filter parameters are optional and combine with AND logic.
                   **excludeIngredients** can be repeated: `?excludeIngredients=potato&excludeIngredients=cream`
                   """,
               responses = {
                   @ApiResponse(responseCode = "200", description = "Paginated list of matching recipes"),
                   @ApiResponse(responseCode = "400", description = "Invalid filter parameter", content = @Content)
               })
    public ResponseEntity<Page<RecipeResponse>> findAll(
            @Valid RecipeFilterParams filters,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        log.debug("GET /api/v1/recipes — page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        return ResponseEntity.ok(recipeService.findAll(filters, pageable));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a recipe (full replace)",
               responses = {
                   @ApiResponse(responseCode = "200", description = "Recipe updated"),
                   @ApiResponse(responseCode = "400", description = "Validation error", content = @Content),
                   @ApiResponse(responseCode = "404", description = "Recipe not found", content = @Content),
                   @ApiResponse(responseCode = "409", description = "Concurrent update conflict", content = @Content)
               })
    public ResponseEntity<RecipeResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateRecipeRequest request) {
        log.debug("PUT /api/v1/recipes/{} — updatedBy='{}'", id, request.getUpdatedBy());
        return ResponseEntity.ok(recipeService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a recipe",
               responses = {
                   @ApiResponse(responseCode = "204", description = "Recipe deleted"),
                   @ApiResponse(responseCode = "404", description = "Recipe not found", content = @Content)
               })
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        log.debug("DELETE /api/v1/recipes/{}", id);
        recipeService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

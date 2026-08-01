package com.recipemanagement.service;

import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.RecipeFilterParams;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import com.recipemanagement.dto.response.RecipeResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface RecipeService {

    RecipeResponse create(CreateRecipeRequest request);

    RecipeResponse findById(UUID id);

    Page<RecipeResponse> findAll(RecipeFilterParams filters, Pageable pageable);

    RecipeResponse update(UUID id, UpdateRecipeRequest request);

    void delete(UUID id);
}

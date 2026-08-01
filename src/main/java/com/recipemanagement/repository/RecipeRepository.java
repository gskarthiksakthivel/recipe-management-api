package com.recipemanagement.repository;

import com.recipemanagement.domain.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface RecipeRepository
        extends JpaRepository<Recipe, UUID>, JpaSpecificationExecutor<Recipe> {
    // JpaSpecificationExecutor provides findAll(Specification, Pageable) used by the filter endpoint.
    // No custom query methods are needed — all query composition is done via Specifications.
}

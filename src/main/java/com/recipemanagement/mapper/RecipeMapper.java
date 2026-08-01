package com.recipemanagement.mapper;

import com.recipemanagement.domain.Recipe;
import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import com.recipemanagement.dto.response.RecipeResponse;
import org.mapstruct.*;

/**
 * MapStruct mapper between the {@link Recipe} JPA entity and its API DTOs.
 *
 * <p>MapStruct generates a Spring {@code @Component} implementation at compile time
 * (configured globally via {@code -Amapstruct.defaultComponentModel=spring}).
 * No reflection is used at runtime — mapping code is plain Java.
 */
@Mapper
public interface RecipeMapper {

    /**
     * Maps a creation request to a new Recipe entity.
     *
     * <p>Fields managed by JPA ({@code id}, {@code createdAt}, {@code version})
     * and fields not present in the request ({@code contributors}, {@code updatedAt})
     * are explicitly ignored so MapStruct does not attempt to set them.
     */
    @Mapping(target = "id",           ignore = true)
    @Mapping(target = "createdAt",    ignore = true)
    @Mapping(target = "updatedAt",    ignore = true)
    @Mapping(target = "version",      ignore = true)
    @Mapping(target = "contributors", ignore = true)
    Recipe toEntity(CreateRecipeRequest request);

    /**
     * Updates an existing Recipe entity in-place from an update request.
     *
     * <p>{@code @MappingTarget} tells MapStruct to mutate the provided entity
     * rather than create a new one, preserving JPA-managed state
     * ({@code id}, {@code createdBy}, {@code createdAt}, {@code version}).
     *
     * <p>{@code contributors} is excluded here because the service layer appends
     * the updater's email to the set rather than replacing the entire collection.
     */
    @Mapping(target = "id",           ignore = true)
    @Mapping(target = "createdBy",    ignore = true)
    @Mapping(target = "createdAt",    ignore = true)
    @Mapping(target = "updatedAt",    ignore = true)
    @Mapping(target = "version",      ignore = true)
    @Mapping(target = "contributors", ignore = true)
    void updateEntityFromRequest(UpdateRecipeRequest request, @MappingTarget Recipe recipe);

    /**
     * Maps a Recipe entity to its API response representation.
     * All fields map by name — no explicit mappings required.
     */
    RecipeResponse toResponse(Recipe recipe);
}

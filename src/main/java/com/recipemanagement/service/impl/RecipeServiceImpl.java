package com.recipemanagement.service.impl;

import com.recipemanagement.domain.Recipe;
import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.RecipeFilterParams;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import com.recipemanagement.dto.response.RecipeResponse;
import com.recipemanagement.exception.ConcurrentUpdateException;
import com.recipemanagement.exception.RecipeNotFoundException;
import com.recipemanagement.infrastructure.notification.RecipeEvent;
import com.recipemanagement.mapper.RecipeMapper;
import com.recipemanagement.repository.RecipeRepository;
import com.recipemanagement.repository.specification.RecipeSpecification;
import com.recipemanagement.service.NotificationPublisher;
import com.recipemanagement.service.RecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecipeServiceImpl implements RecipeService {

    private final RecipeRepository      repository;
    private final RecipeMapper          mapper;
    private final NotificationPublisher notificationPublisher;

    // ── Create ────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public RecipeResponse create(CreateRecipeRequest request) {
        Recipe recipe = mapper.toEntity(request);
        // Normalise e-mail to lower-case for consistent storage and comparison.
        recipe.setCreatedBy(request.getCreatedBy().toLowerCase().trim());

        Recipe saved = repository.save(recipe);
        log.info("Created recipe [id={}] '{}' by [{}]",
                saved.getId(), saved.getName(), saved.getCreatedBy());

        notificationPublisher.publish(saved, RecipeEvent.Type.CREATED);
        return mapper.toResponse(saved);
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public RecipeResponse findById(UUID id) {
        log.debug("Fetching recipe [id={}]", id);
        return mapper.toResponse(findRecipeOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecipeResponse> findAll(RecipeFilterParams filters, Pageable pageable) {
        log.debug("Listing recipes — filters: vegetarian={}, servings={}, excludeIngredients={}, page={}, size={}",
                filters.getVegetarian(), filters.getServings(),
                filters.getExcludeIngredients(), pageable.getPageNumber(), pageable.getPageSize());
        Specification<Recipe> spec = buildSpecification(filters);
        Page<RecipeResponse> result = repository.findAll(spec, pageable).map(mapper::toResponse);
        log.debug("Found {} recipe(s) matching filters (total={})",
                result.getNumberOfElements(), result.getTotalElements());
        return result;
    }

    // ── Update ────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public RecipeResponse update(UUID id, UpdateRecipeRequest request) {
        Recipe recipe = findRecipeOrThrow(id);

        // MapStruct clears + refills the ingredients set in-place on the
        // Hibernate PersistentSet, preserving the collection reference so
        // Hibernate detects the change correctly.
        mapper.updateEntityFromRequest(request, recipe);

        // Append the updater's e-mail to the contributors set.
        // The DB composite PK (recipe_id, contributor_email) guarantees no duplicates.
        recipe.getContributors().add(request.getUpdatedBy().toLowerCase().trim());

        try {
            // saveAndFlush forces an immediate SQL UPDATE so the optimistic-lock
            // conflict is detected here rather than at transaction commit, allowing
            // us to return a clean 409 response instead of a rollback exception.
            Recipe saved = repository.saveAndFlush(recipe);
            log.info("Updated recipe [id={}] by [{}]", id, request.getUpdatedBy());

            notificationPublisher.publish(saved, RecipeEvent.Type.UPDATED);
            return mapper.toResponse(saved);

        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new ConcurrentUpdateException(id);
        }
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public void delete(UUID id) {
        // findRecipeOrThrow issues a single SELECT and throws RecipeNotFoundException
        // if absent — eliminating the existsById + deleteById TOCTOU race and the
        // extra COUNT query that pattern required.
        Recipe recipe = findRecipeOrThrow(id);
        repository.delete(recipe);
        log.info("Deleted recipe [id={}]", id);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Recipe findRecipeOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecipeNotFoundException(id));
    }

    /**
     * Composes a JPA {@link Specification} from the active filter parameters.
     * Each predicate is only applied when the corresponding parameter is non-null,
     * allowing any combination of filters (including none) in a single query.
     */
    private Specification<Recipe> buildSpecification(RecipeFilterParams filters) {
        Specification<Recipe> spec = Specification.where(null);

        if (filters.getVegetarian() != null) {
            spec = spec.and(RecipeSpecification.isVegetarian(filters.getVegetarian()));
        }
        if (filters.getServings() != null) {
            spec = spec.and(RecipeSpecification.hasServings(filters.getServings()));
        }
        if (filters.getExcludeIngredients() != null
                && !filters.getExcludeIngredients().isEmpty()) {
            spec = spec.and(
                    RecipeSpecification.excludesIngredients(filters.getExcludeIngredients()));
        }

        return spec;
    }
}

package com.recipemanagement.service;

import com.recipemanagement.domain.Recipe;
import com.recipemanagement.dto.request.CreateRecipeRequest;
import com.recipemanagement.dto.request.RecipeFilterParams;
import com.recipemanagement.dto.request.UpdateRecipeRequest;
import com.recipemanagement.dto.response.RecipeResponse;
import com.recipemanagement.exception.ConcurrentUpdateException;
import com.recipemanagement.exception.RecipeNotFoundException;
import com.recipemanagement.infrastructure.notification.RecipeEvent;
import com.recipemanagement.infrastructure.notification.RecipeEventPublisher;
import com.recipemanagement.mapper.RecipeMapper;
import com.recipemanagement.repository.RecipeRepository;
import com.recipemanagement.service.impl.RecipeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.OffsetDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecipeServiceImplTest {

    @Mock RecipeRepository    repository;
    @Mock RecipeMapper        mapper;
    @Mock RecipeEventPublisher eventPublisher;

    @InjectMocks RecipeServiceImpl service;

    private Recipe sampleRecipe;
    private RecipeResponse sampleResponse;

    @BeforeEach
    void setUp() {
        sampleRecipe = Recipe.builder()
                .id(UUID.randomUUID())
                .name("Test Recipe")
                .instructions("Test instructions")
                .servings(4)
                .vegetarian(true)
                .createdBy("test@example.com")
                .ingredients(new LinkedHashSet<>(Set.of("tomato", "garlic")))
                .contributors(new LinkedHashSet<>())
                .createdAt(OffsetDateTime.now())
                .build();

        sampleResponse = new RecipeResponse();
        sampleResponse.setId(sampleRecipe.getId());
        sampleResponse.setName(sampleRecipe.getName());
        sampleResponse.setServings(sampleRecipe.getServings());
        sampleResponse.setVegetarian(true);
        sampleResponse.setCreatedBy("test@example.com");
        sampleResponse.setIngredients(sampleRecipe.getIngredients());
        sampleResponse.setContributors(new LinkedHashSet<>());
        sampleResponse.setCreatedAt(sampleRecipe.getCreatedAt());
    }

    // ── Create ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("saves entity, normalises email to lowercase, publishes CREATED event")
        void create_happy_path() {
            CreateRecipeRequest req = CreateRecipeRequest.builder()
                    .name("Test Recipe")
                    .instructions("Test instructions")
                    .servings(4)
                    .vegetarian(true)
                    .ingredients(Set.of("tomato"))
                    .createdBy("TEST@Example.COM")
                    .build();

            when(mapper.toEntity(req)).thenReturn(sampleRecipe);
            when(repository.save(sampleRecipe)).thenReturn(sampleRecipe);
            when(mapper.toResponse(sampleRecipe)).thenReturn(sampleResponse);

            RecipeResponse result = service.create(req);

            assertThat(result).isEqualTo(sampleResponse);
            assertThat(sampleRecipe.getCreatedBy()).isEqualTo("test@example.com");
            verify(repository).save(sampleRecipe);
            verify(eventPublisher).publish(sampleRecipe, RecipeEvent.Type.CREATED);
        }
    }

    // ── FindById ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("findById()")
    class FindById {

        @Test
        @DisplayName("returns response when recipe exists")
        void findById_found() {
            when(repository.findById(sampleRecipe.getId())).thenReturn(Optional.of(sampleRecipe));
            when(mapper.toResponse(sampleRecipe)).thenReturn(sampleResponse);

            RecipeResponse result = service.findById(sampleRecipe.getId());

            assertThat(result.getId()).isEqualTo(sampleRecipe.getId());
        }

        @Test
        @DisplayName("throws RecipeNotFoundException when ID does not exist")
        void findById_notFound() {
            UUID missing = UUID.randomUUID();
            when(repository.findById(missing)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.findById(missing))
                    .isInstanceOf(RecipeNotFoundException.class)
                    .hasMessageContaining(missing.toString());
        }
    }

    // ── FindAll ────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("findAll()")
    class FindAll {

        @Test
        @DisplayName("returns empty page when no recipes match filters")
        void findAll_emptyResult() {
            when(repository.findAll(any(Specification.class), any(PageRequest.class)))
                    .thenReturn(Page.empty());

            RecipeFilterParams filters = new RecipeFilterParams();
            filters.setVegetarian(true);
            Page<RecipeResponse> result = service.findAll(filters, PageRequest.of(0, 20));

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("returns page of responses when recipes exist")
        void findAll_withResults() {
            Page<Recipe> page = new PageImpl<>(List.of(sampleRecipe));
            when(repository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(page);
            when(mapper.toResponse(sampleRecipe)).thenReturn(sampleResponse);

            RecipeFilterParams filters = new RecipeFilterParams();
            Page<RecipeResponse> result = service.findAll(filters, PageRequest.of(0, 20));

            assertThat(result).hasSize(1);
            assertThat(result.getContent().get(0).getId()).isEqualTo(sampleRecipe.getId());
        }

        @Test
        @DisplayName("applies no predicates when all filter params are null")
        void findAll_noFilters() {
            when(repository.findAll(any(Specification.class), any(PageRequest.class)))
                    .thenReturn(new PageImpl<>(List.of(sampleRecipe)));
            when(mapper.toResponse(any())).thenReturn(sampleResponse);

            service.findAll(new RecipeFilterParams(), PageRequest.of(0, 20));

            // Verify that findAll was called (spec is Specification.where(null) — a no-op).
            verify(repository).findAll(any(Specification.class), any(PageRequest.class));
        }
    }

    // ── Update ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("update()")
    class Update {

        @Test
        @DisplayName("appends updater email (lowercased) to contributors and publishes UPDATED event")
        void update_appendsContributor() {
            UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                    .name("Updated")
                    .instructions("Updated instructions")
                    .servings(2)
                    .vegetarian(false)
                    .ingredients(Set.of("onion"))
                    .updatedBy("UPDATER@Example.COM")
                    .build();

            when(repository.findById(sampleRecipe.getId())).thenReturn(Optional.of(sampleRecipe));
            when(repository.saveAndFlush(sampleRecipe)).thenReturn(sampleRecipe);
            when(mapper.toResponse(sampleRecipe)).thenReturn(sampleResponse);

            service.update(sampleRecipe.getId(), req);

            assertThat(sampleRecipe.getContributors()).contains("updater@example.com");
            verify(eventPublisher).publish(sampleRecipe, RecipeEvent.Type.UPDATED);
        }

        @Test
        @DisplayName("same contributor updating twice appears only once in contributors set")
        void update_deduplicatesContributor() {
            UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                    .name("Updated")
                    .instructions("Instructions")
                    .servings(2)
                    .vegetarian(false)
                    .ingredients(Set.of("onion"))
                    .updatedBy("same@example.com")
                    .build();

            when(repository.findById(sampleRecipe.getId())).thenReturn(Optional.of(sampleRecipe));
            when(repository.saveAndFlush(sampleRecipe)).thenReturn(sampleRecipe);
            when(mapper.toResponse(sampleRecipe)).thenReturn(sampleResponse);

            service.update(sampleRecipe.getId(), req);
            service.update(sampleRecipe.getId(), req);

            assertThat(sampleRecipe.getContributors())
                    .hasSize(1)
                    .containsExactly("same@example.com");
        }

        @Test
        @DisplayName("throws RecipeNotFoundException when recipe does not exist")
        void update_notFound() {
            UUID missing = UUID.randomUUID();
            when(repository.findById(missing)).thenReturn(Optional.empty());

            UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                    .name("x").instructions("y").servings(1)
                    .updatedBy("u@example.com").ingredients(Set.of()).build();

            assertThatThrownBy(() -> service.update(missing, req))
                    .isInstanceOf(RecipeNotFoundException.class);
        }

        @Test
        @DisplayName("throws ConcurrentUpdateException on optimistic lock conflict")
        void update_concurrentConflict() {
            UpdateRecipeRequest req = UpdateRecipeRequest.builder()
                    .name("x").instructions("y").servings(1)
                    .updatedBy("u@example.com").ingredients(Set.of()).build();

            when(repository.findById(sampleRecipe.getId())).thenReturn(Optional.of(sampleRecipe));
            when(repository.saveAndFlush(any()))
                    .thenThrow(new ObjectOptimisticLockingFailureException(Recipe.class, sampleRecipe.getId()));

            assertThatThrownBy(() -> service.update(sampleRecipe.getId(), req))
                    .isInstanceOf(ConcurrentUpdateException.class);
        }
    }

    // ── Delete ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("delete()")
    class Delete {

        @Test
        @DisplayName("deletes recipe when it exists")
        void delete_found() {
            when(repository.findById(sampleRecipe.getId())).thenReturn(Optional.of(sampleRecipe));

            service.delete(sampleRecipe.getId());

            verify(repository).delete(sampleRecipe);
        }

        @Test
        @DisplayName("throws RecipeNotFoundException when recipe does not exist")
        void delete_notFound() {
            UUID missing = UUID.randomUUID();
            when(repository.findById(missing)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.delete(missing))
                    .isInstanceOf(RecipeNotFoundException.class);
            verify(repository, never()).delete(any(Recipe.class));
        }
    }
}

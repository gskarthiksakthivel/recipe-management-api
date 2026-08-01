package com.recipemanagement.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "recipes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Recipe {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String instructions;

    @Column(nullable = false)
    private int servings;

    @Column(name = "is_vegetarian", nullable = false)
    private boolean vegetarian;

    // Immutable after creation — updatable=false prevents any UPDATE touching this column.
    @Column(name = "created_by", nullable = false, updatable = false)
    private String createdBy;

    /*
     * Lazy-loaded element collections avoid a Cartesian-product JOIN when
     * both collections are fetched together and prevent the Hibernate
     * "cannot simultaneously fetch multiple bags" exception.
     * Service methods annotated @Transactional ensure the session is open
     * when these collections are accessed before mapping to a DTO.
     */
    /*
     * @BatchSize instructs Hibernate to load all outstanding collections for
     * the current page in a single IN-clause query rather than one query per
     * recipe.  For a page of 20 recipes, this reduces N+1 to 3 total queries
     * (recipes + batched ingredients + batched contributors).
     *
     * @Builder.Default makes the Lombok builder initialise the field to a new
     * set; without it the builder would produce null.  Note: Lombok's no-arg
     * constructor does NOT respect @Builder.Default — @PrePersist guards this.
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "recipe_ingredients",
            joinColumns = @JoinColumn(name = "recipe_id")
    )
    @Column(name = "ingredient")
    @BatchSize(size = 25)
    @Builder.Default
    private Set<String> ingredients = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "recipe_contributors",
            joinColumns = @JoinColumn(name = "recipe_id")
    )
    @Column(name = "contributor_email")
    @BatchSize(size = 25)
    @Builder.Default
    private Set<String> contributors = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    // Optimistic locking – prevents silent lost updates under concurrency.
    @Version
    private Long version;

    @PrePersist
    private void prePersist() {
        createdAt = OffsetDateTime.now();
        // Guard: Lombok's no-arg constructor does not apply @Builder.Default initialisers.
        // MapStruct uses the no-arg constructor + setters, so ingredients/contributors can
        // arrive here as null when a new entity is created via the mapper.
        if (ingredients == null)  ingredients  = new LinkedHashSet<>();
        if (contributors == null) contributors = new LinkedHashSet<>();
    }

    @PreUpdate
    private void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

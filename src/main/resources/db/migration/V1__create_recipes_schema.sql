-- ============================================================
-- Recipe Management Schema  –  V1
-- ============================================================

CREATE TABLE recipes (
    id              UUID                        NOT NULL,
    name            VARCHAR(255)                NOT NULL,
    instructions    TEXT                        NOT NULL,
    servings        INTEGER                     NOT NULL,
    is_vegetarian   BOOLEAN                     NOT NULL DEFAULT FALSE,
    created_by      VARCHAR(255)                NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE    NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE,
    version         BIGINT                      NOT NULL DEFAULT 0,

    CONSTRAINT pk_recipes            PRIMARY KEY (id),
    CONSTRAINT chk_recipes_servings  CHECK (servings > 0)
);

-- Ingredients stored as a simple ordered collection of strings.
-- No separate Ingredient entity is needed; normalisation at this
-- level would add join complexity with zero query benefit.
CREATE TABLE recipe_ingredients (
    recipe_id   UUID            NOT NULL,
    ingredient  VARCHAR(255)    NOT NULL,

    CONSTRAINT fk_ingredients_recipe
        FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE
);

-- Contributors (updater e-mail addresses) are stored as a set –
-- the composite PK enforces uniqueness so the same e-mail cannot
-- appear twice for the same recipe.
CREATE TABLE recipe_contributors (
    recipe_id           UUID            NOT NULL,
    contributor_email   VARCHAR(255)    NOT NULL,

    CONSTRAINT pk_recipe_contributors
        PRIMARY KEY (recipe_id, contributor_email),
    CONSTRAINT fk_contributors_recipe
        FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE
);

-- ── Indexes for the three supported filter axes ───────────────
CREATE INDEX idx_recipe_vegetarian ON recipes (is_vegetarian);
CREATE INDEX idx_recipe_servings   ON recipes (servings);
CREATE INDEX idx_recipe_created_at ON recipes (created_at DESC);

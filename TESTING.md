# Testing Guide

## Prerequisites

- Java 21 + Maven 3.9+ installed
- Docker Desktop running (for integration tests only)

---

## Start the Application

```bash
mvn spring-boot:run
```

Wait until the console prints `Started RecipeManagementApplication`. The app starts on **http://localhost:8080** using an in-memory H2 database.

On startup **10 seed recipes** are automatically inserted covering a mix of vegetarian/non-vegetarian, different serving sizes (2, 3, 4, 6), and diverse ingredients — ready for filter testing immediately.

Open Swagger UI: **http://localhost:8080/swagger-ui.html**

Click any endpoint → **Try it out** → fill in the inputs → **Execute**.

---

## Key Test Scenarios

### 1 — Create a Recipe

`POST /api/v1/recipes`

```json
{
  "name": "Pasta Primavera",
  "instructions": "Boil pasta. Sauté vegetables in olive oil. Combine and serve.",
  "servings": 4,
  "vegetarian": true,
  "ingredients": ["pasta", "zucchini", "cherry tomatoes", "olive oil", "garlic"],
  "createdBy": "chef@example.com"
}
```

Expected: **201 Created** + `Location` header with the new recipe URL.
Copy the `id` from the response — needed for update and delete tests.

---

### 2 — Combined Filter (core requirement)

`GET /api/v1/recipes?vegetarian=true&servings=4&excludeIngredients=potatoes`

Expected: **200 OK** — only recipes that are vegetarian AND serve 4 AND contain no potatoes.
From seed data only **Mushroom Risotto** matches.

---

### 3 — Exclude Multiple Ingredients

`GET /api/v1/recipes?excludeIngredients=potatoes&excludeIngredients=salmon+fillet`

Expected: Potato and Leek Soup AND Salmon Teriyaki are both removed from results.

---

### 4 — Update a Recipe (contributor tracking)

`PUT /api/v1/recipes/{id}` — use the `id` from scenario 1.

```json
{
  "name": "Pasta Primavera (Updated)",
  "instructions": "Boil pasta al dente. Sauté vegetables in butter. Add parmesan.",
  "servings": 6,
  "vegetarian": true,
  "ingredients": ["pasta", "zucchini", "butter", "parmesan"],
  "updatedBy": "editor@example.com"
}
```

Expected: **200 OK**
- `contributors` contains `"editor@example.com"`
- `createdBy` still shows `"chef@example.com"` — immutable by design

---

### 5 — Concurrent Update Conflict (409)

Send the same PUT request twice simultaneously (or send once, note the `version` field, then send again with a stale version via a direct HTTP client).

Expected: **409 Conflict** — `"title": "Concurrent Update Conflict"`

---

### 6 — Get by ID — Not Found

`GET /api/v1/recipes/00000000-0000-0000-0000-000000000000`

Expected: **404 Not Found** — body shows `"title": "Recipe Not Found"`

---

### 7 — Contributor Deduplication

Call the same PUT from scenario 4 again with the same `updatedBy: "editor@example.com"`.

Expected: **200 OK** — `contributors` still has exactly **1 entry**, no duplicates.

---

### 8 — Delete a Recipe

`DELETE /api/v1/recipes/{id}`

Expected: **204 No Content**

Then `GET /api/v1/recipes/{id}` with the same id → **404 Not Found**

Delete the same id again → **404 Not Found** (not a 500)

---

### 9 — Validation Errors

`POST /api/v1/recipes` with invalid body:

```json
{
  "name": "",
  "instructions": "Some instructions.",
  "servings": 0,
  "ingredients": [],
  "createdBy": "not-an-email"
}
```

Expected: **400 Bad Request** — response contains `errors` object with a message per invalid field.

---

## Running Tests

```bash
# Unit + WebMvcTest (fast — no Docker required)
mvn test -Dtest="RecipeControllerTest,RecipeServiceImplTest,RecipeSpecificationTest"

# Full suite including Testcontainers integration tests (Docker must be running)
mvn verify
```

JaCoCo HTML coverage report generated at:
```
target/site/jacoco/index.html
```

| Test Class | Type | Count |
|---|---|---|
| `RecipeControllerTest` | `@WebMvcTest` — no Docker | 11 |
| `RecipeServiceImplTest` | Mockito unit tests | 12 |
| `RecipeSpecificationTest` | `@DataJpaTest` | 5 |
| `RecipeControllerIntegrationTest` | Testcontainers + PostgreSQL 16 | 16 |
| `RecipeManagementApplicationTests` | Spring context load | 1 |
| **Total** | | **45** |

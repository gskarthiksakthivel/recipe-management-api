package com.recipemanagement.infrastructure.notification;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Set;
import java.util.UUID;

/**
 * Domain event published whenever a recipe is created or updated.
 *
 * <p>The recipient list (creator + all past contributors) is resolved while
 * the Hibernate session is still open and embedded directly in the event.
 * This avoids any lazy-loading or session-closed issues inside the
 * {@code @Async} listener that processes the event on a separate thread.
 */
@Getter
@RequiredArgsConstructor
public class RecipeEvent {

    public enum Type { CREATED, UPDATED }

    private final UUID   recipeId;
    private final String recipeName;
    private final Type   type;

    /** E-mail addresses of every person who should receive a notification. */
    private final Set<String> recipientEmails;
}

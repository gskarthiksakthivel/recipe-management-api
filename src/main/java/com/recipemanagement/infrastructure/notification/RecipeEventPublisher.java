package com.recipemanagement.infrastructure.notification;

import com.recipemanagement.domain.Recipe;
import com.recipemanagement.service.NotificationPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * In-process implementation of {@link NotificationPublisher}.
 *
 * <p>Wraps Spring's {@link ApplicationEventPublisher} to construct and publish
 * {@link RecipeEvent}s with the correct recipient list.
 *
 * <p>This must be called while the Hibernate session is still open so that
 * the lazy-loaded {@code contributors} and {@code createdBy} fields are
 * accessible without a {@code LazyInitializationException}.
 *
 * <p>Production swap: replace this bean with an Azure Service Bus implementation
 * of {@link NotificationPublisher} — no service code changes required.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecipeEventPublisher implements NotificationPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    public void publish(Recipe recipe, RecipeEvent.Type type) {
        Set<String> recipients = new LinkedHashSet<>();
        recipients.add(recipe.getCreatedBy());          // creator always notified
        recipients.addAll(recipe.getContributors());    // all updaters notified

        RecipeEvent event = new RecipeEvent(
                recipe.getId(),
                recipe.getName(),
                type,
                recipients
        );

        log.debug("Publishing {} event for recipe [id={}] to {} recipient(s)",
                type, recipe.getId(), recipients.size());

        applicationEventPublisher.publishEvent(event);
    }
}

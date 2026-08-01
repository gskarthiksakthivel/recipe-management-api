package com.recipemanagement.service;

import com.recipemanagement.domain.Recipe;
import com.recipemanagement.infrastructure.notification.RecipeEvent;

/**
 * Port that the service layer uses to dispatch recipe notifications.
 *
 * <p>Defined in the service package so the high-level policy (service) owns
 * the contract; the infrastructure package provides the implementation.
 * Swap the implementation (e.g. in-process event → Azure Service Bus) without
 * touching any service code.
 */
public interface NotificationPublisher {
    void publish(Recipe recipe, RecipeEvent.Type type);
}
